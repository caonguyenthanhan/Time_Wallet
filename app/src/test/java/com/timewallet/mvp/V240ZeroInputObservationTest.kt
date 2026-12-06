package com.timewallet.mvp

import com.timewallet.mvp.data.local.TimeWalletDatabase
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.observation.AppCategoryClassifier
import com.timewallet.mvp.domain.observation.ClassificationSource
import com.timewallet.mvp.domain.observation.ObservationDataType
import com.timewallet.mvp.domain.observation.ObservationSyncStatus
import com.timewallet.mvp.domain.observation.ObservationSyncWindow
import com.timewallet.mvp.domain.observation.ObservedAppSession
import com.timewallet.mvp.domain.observation.ObservedGroup
import com.timewallet.mvp.domain.observation.ObservedScreenSession
import com.timewallet.mvp.domain.observation.RawUsageEvent
import com.timewallet.mvp.domain.observation.RawUsageEventType
import com.timewallet.mvp.domain.observation.UsageEventsReconstructor
import com.timewallet.mvp.domain.observation.ZeroInputPulseEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class V240ZeroInputObservationTest {

    private val vnZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun epochMs(date: String, hour: Int, minute: Int, second: Int = 0): Long {
        val ld = LocalDate.parse(date)
        return ZonedDateTime.of(ld.year, ld.monthValue, ld.dayOfMonth, hour, minute, second, 0, vnZone)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun reconstructor_splitsSessionsAcrossMidnightAndFiltersSystemUi() {
        val start = epochMs("2026-12-05", 23, 0)
        val end = epochMs("2026-12-06", 1, 0)
        val events = listOf(
            RawUsageEvent(epochMs("2026-12-05", 23, 44), RawUsageEventType.SCREEN_INTERACTIVE),
            RawUsageEvent(epochMs("2026-12-05", 23, 44, 5), RawUsageEventType.KEYGUARD_HIDDEN),
            RawUsageEvent(epochMs("2026-12-05", 23, 44, 10), RawUsageEventType.ACTIVITY_RESUMED, "com.android.systemui"),
            RawUsageEvent(epochMs("2026-12-05", 23, 45), RawUsageEventType.ACTIVITY_RESUMED, "com.google.android.youtube"),
            RawUsageEvent(epochMs("2026-12-06", 0, 20), RawUsageEventType.ACTIVITY_PAUSED, "com.google.android.youtube"),
            RawUsageEvent(epochMs("2026-12-06", 0, 20, 5), RawUsageEventType.SCREEN_NON_INTERACTIVE)
        )

        val res = UsageEventsReconstructor.reconstruct(
            rawEvents = events,
            windowStartMs = start,
            windowEndMs = end,
            zoneId = vnZone,
            labelResolver = { if (it.contains("youtube")) "YouTube" else it }
        )

        assertTrue("SystemUI must be filtered out", res.appSessions.none { it.packageName == "com.android.systemui" })
        assertEquals(2, res.appSessions.size)
        assertEquals("2026-12-05", res.appSessions[0].dateLocal)
        assertEquals(15L * 60L, res.appSessions[0].durationSeconds)
        assertEquals("2026-12-06", res.appSessions[1].dateLocal)
        assertEquals(20L * 60L, res.appSessions[1].durationSeconds)
        assertEquals(2, res.screenSessions.size)
        assertTrue(res.screenSessions.all { it.unlocked })
    }

    @Test
    fun reconstructor_capsOrphanSessionOnRebootAndDetectsOsRetentionGap() {
        val start = epochMs("2026-12-01", 0, 0)
        val end = epochMs("2026-12-06", 12, 0)
        // OS only retained events starting 2026-12-05 (4-day retention gap!) + reboot while app open
        val events = listOf(
            RawUsageEvent(epochMs("2026-12-05", 20, 0), RawUsageEventType.ACTIVITY_RESUMED, "com.zing.zalo"),
            RawUsageEvent(epochMs("2026-12-06", 7, 0), RawUsageEventType.DEVICE_STARTUP),
            RawUsageEvent(epochMs("2026-12-06", 8, 0), RawUsageEventType.ACTIVITY_RESUMED, "com.github.android"),
            RawUsageEvent(epochMs("2026-12-06", 8, 25), RawUsageEventType.SCREEN_NON_INTERACTIVE)
        )

        val res = UsageEventsReconstructor.reconstruct(
            rawEvents = events,
            windowStartMs = start,
            windowEndMs = end,
            zoneId = vnZone
        )

        assertNotNull("Must report OS retention gap when earliest event is days after windowStart", res.retentionGap)
        assertEquals(ObservationSyncStatus.OS_RETENTION_GAP, res.retentionGap?.status)
        val zalo = res.appSessions.first { it.packageName == "com.zing.zalo" }
        assertTrue("Orphan session before reboot must be capped <= 5 min, not 11 hours", zalo.durationSeconds <= 300L)
        val gh = res.appSessions.first { it.packageName == "com.github.android" }
        assertEquals(25L * 60L, gh.durationSeconds)
    }

    @Test
    fun classifier_neverOverwritesUserConfirmedRuleWithInferred() {
        val inferred = AppCategoryClassifier.resolve(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            androidCategory = AppCategoryClassifier.ANDROID_CATEGORY_VIDEO,
            existingRule = null,
            nowMs = 1_000L
        )
        assertEquals(ObservedGroup.ENTERTAINMENT_VIDEO, inferred.group)
        assertEquals(ClassificationSource.SYSTEM_INFERRED, inferred.source)

        val userConfirmed = AppCategoryClassifier.applyUserOverride(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            newGroup = ObservedGroup.LEARNING_READING,
            nowMs = 2_000L
        )
        assertEquals(ObservedGroup.LEARNING_READING, userConfirmed.group)
        assertEquals(ClassificationSource.USER_CONFIRMED, userConfirmed.source)

        // Subsequent inference runs MUST keep USER_CONFIRMED untouched
        val afterResync = AppCategoryClassifier.resolve(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            androidCategory = AppCategoryClassifier.ANDROID_CATEGORY_VIDEO,
            existingRule = userConfirmed,
            nowMs = 3_000L
        )
        assertEquals(ObservedGroup.LEARNING_READING, afterResync.group)
        assertEquals(ClassificationSource.USER_CONFIRMED, afterResync.source)
    }

    @Test
    fun pulseEngine_answersAllFiveQuestionsLocallyWithoutFabricatingData() {
        val today = "2026-12-06"
        val nowMs = epochMs(today, 18, 0)

        // Current week sessions (today + yesterday) & prior week sessions (10 days ago)
        val appSessions = listOf(
            // Today: 45m YouTube (confirmed Learning), 30m Facebook (Social, overlaps planned 09:00-11:00), 15m unknown app
            ObservedAppSession("s1", "com.google.android.youtube", "YouTube", today, epochMs(today, 7, 30), epochMs(today, 8, 15), 2700L),
            ObservedAppSession("s2", "com.facebook.katana", "Facebook", today, epochMs(today, 9, 30), epochMs(today, 10, 0), 1800L),
            ObservedAppSession("s3", "com.custom.mystery", "Mystery", today, epochMs(today, 14, 0), epochMs(today, 14, 15), 900L),
            // Late-night session yesterday 23:20-23:55 (35m)
            ObservedAppSession("s4", "com.facebook.katana", "Facebook", "2026-12-05", epochMs("2026-12-05", 23, 20), epochMs("2026-12-05", 23, 55), 2100L),
            // Prior week: 30m Social
            ObservedAppSession("p1", "com.facebook.katana", "Facebook", "2026-11-26", epochMs("2026-11-26", 12, 0), epochMs("2026-11-26", 12, 30), 1800L)
        )

        // 6 short pickups (< 2m) out of 8 total -> triggers fragmentation insight
        val screenSessions = (0 until 6).map { i ->
            val st = epochMs(today, 11, i * 5)
            ObservedScreenSession("scr_short_$i", today, st, st + 45_000L, 45L, unlocked = true)
        } + listOf(
            ObservedScreenSession("scr_long_1", today, epochMs(today, 7, 30), epochMs(today, 8, 15), 2700L, unlocked = true),
            ObservedScreenSession("scr_long_2", today, epochMs(today, 9, 30), epochMs(today, 10, 0), 1800L, unlocked = true)
        )

        val rules = mapOf(
            "com.google.android.youtube" to AppCategoryClassifier.applyUserOverride(
                "com.google.android.youtube", "YouTube", ObservedGroup.LEARNING_READING, nowMs = nowMs
            )
        )

        val plannedBlock = LedgerRecord(
            id = "plan_1",
            source = "manual",
            layer = TimeLayer.PLANNED,
            createdAt = nowMs - 3600_000L,
            userConfirmedAt = nowMs - 3600_000L,
            category = TimeCategory.WORK,
            title = "Deep coding sprint",
            date = today,
            durationSeconds = 7200L,
            startedAt = epochMs(today, 9, 0),
            endedAt = epochMs(today, 11, 0),
            timezone = vnZone.id,
            status = "PLANNED",
            idempotencyKey = "plan_1"
        )
        val confirmedBlock = LedgerRecord(
            id = "conf_1",
            source = "timer",
            layer = TimeLayer.MEASURED,
            createdAt = nowMs - 7200_000L,
            userConfirmedAt = nowMs - 7200_000L,
            category = TimeCategory.WORK,
            title = "Backend API",
            date = today,
            durationSeconds = 3600L,
            startedAt = epochMs(today, 15, 0),
            endedAt = epochMs(today, 16, 0),
            timezone = vnZone.id,
            status = "CONFIRMED",
            idempotencyKey = "conf_1"
        )

        val syncWindows = listOf(
            ObservationSyncWindow("w1", epochMs("2026-11-29", 0, 0), epochMs("2026-12-01", 0, 0), ObservationSyncStatus.OS_RETENTION_GAP, 0, nowMs),
            ObservationSyncWindow("w2", epochMs(today, 0, 0), nowMs, ObservationSyncStatus.OK, 42, nowMs)
        )

        val reportVi = ZeroInputPulseEngine.buildReport(
            appSessions = appSessions,
            screenSessions = screenSessions,
            rules = rules,
            syncWindows = syncWindows,
            ledgerRecords = listOf(plannedBlock, confirmedBlock),
            todayDateLocal = today,
            nowEpochMs = nowMs,
            zoneId = vnZone,
            hasUsagePermission = true,
            observationEnabled = true,
            locale = AppLocale.VI
        )

        // 1. Today summary separates Observed (90m), Confirmed (60m), Planned (120m), and Off-phone
        assertEquals(5400L, reportVi.today.observedPhoneSeconds)
        assertEquals(3600L, reportVi.today.confirmedLedgerSeconds)
        assertEquals(7200L, reportVi.today.plannedSeconds)
        assertTrue(reportVi.today.offPhoneUnobservedSeconds > 0L)
        assertEquals(8, reportVi.today.pickupCount)
        assertEquals(6, reportVi.today.shortPickupCount)
        // Confirmed YouTube override applied
        val ytApp = reportVi.today.topApps.first { it.packageName == "com.google.android.youtube" }
        assertEquals(ObservedGroup.LEARNING_READING, ytApp.group)
        assertEquals(ClassificationSource.USER_CONFIRMED, ytApp.classificationSource)

        // 2. Week-over-week delta
        assertEquals(7500L, reportVi.weekComparison.current7dSeconds)
        assertEquals(1800L, reportVi.weekComparison.prior7dSeconds)
        assertEquals(5700L, reportVi.weekComparison.deltaSeconds)
        assertNotNull(reportVi.weekComparison.deltaPercent)

        // 3. Notable patterns (fragmentation + late night) with traceable source
        assertTrue(reportVi.notablePatterns.any { it.id == "fragmentation_today" && it.dataType == ObservationDataType.OBSERVED })
        assertTrue(reportVi.notablePatterns.any { it.id == "late_night_7d" })
        assertTrue(reportVi.notablePatterns.all { it.sourceEvidence.isNotBlank() })

        // 4. Plan vs Reality detected 30m Facebook overlap during 09:00-11:00 planned block
        assertEquals(1, reportVi.planVsReality.size)
        assertEquals(1800L, reportVi.planVsReality.first().observedOverlapSeconds)
        assertEquals("Facebook", reportVi.planVsReality.first().topOverlapAppLabel)

        // 5. Actionable suggestion points to uncategorized app Mystery for 1-tap recategorize
        assertNotNull(reportVi.suggestion)
        assertEquals("com.custom.mystery", reportVi.suggestion?.targetPackageName)

        // 6. Missing data transparency surfaces the OS retention gap
        assertTrue(reportVi.missingDataNotices.any { it.contains("2026-11-29") })

        // English parity check
        val reportEn = ZeroInputPulseEngine.buildReport(
            appSessions = appSessions,
            screenSessions = screenSessions,
            rules = rules,
            syncWindows = syncWindows,
            ledgerRecords = listOf(plannedBlock, confirmedBlock),
            todayDateLocal = today,
            nowEpochMs = nowMs,
            zoneId = vnZone,
            hasUsagePermission = false,
            observationEnabled = true,
            locale = AppLocale.EN
        )
        assertTrue(reportEn.missingDataNotices.any { it.contains("Usage Access", ignoreCase = true) })
        assertTrue(reportEn.observationScopeNote.contains("Android device only", ignoreCase = true))
    }

    @Test
    fun migration8To9_executesCleanlyOnSqliteWithoutTouchingLedger() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE ledger_records (
                        id TEXT PRIMARY KEY NOT NULL,
                        title TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                st.execute("INSERT INTO ledger_records (id, title) VALUES ('r1', 'Keep intact')")

                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVED_APP_SESSIONS_TABLE.trimIndent())
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVED_APP_DATE_INDEX)
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVED_APP_START_INDEX)
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVED_SCREEN_SESSIONS_TABLE.trimIndent())
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVED_SCREEN_DATE_INDEX)
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVED_SCREEN_START_INDEX)
                st.execute(TimeWalletDatabase.SQL_CREATE_APP_CATEGORY_RULES_TABLE.trimIndent())
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVATION_SYNC_WINDOWS_TABLE.trimIndent())
                st.execute(TimeWalletDatabase.SQL_CREATE_OBSERVATION_SYNC_END_INDEX)

                // Verify all 4 tables exist and ledger_records row is untouched
                val tables = mutableSetOf<String>()
                st.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rs ->
                    while (rs.next()) tables += rs.getString(1)
                }
                assertTrue("observed_app_sessions" in tables)
                assertTrue("observed_screen_sessions" in tables)
                assertTrue("app_category_rules" in tables)
                assertTrue("observation_sync_windows" in tables)

                st.executeQuery("SELECT title FROM ledger_records WHERE id='r1'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Keep intact", rs.getString(1))
                }
            }
        }
    }

    @Test
    fun overlappingSyncBoundary_doesNotDoubleCountCrossingSessions() {
        val day = "2026-12-06"
        val t1000 = epochMs(day, 10, 0)
        val t1008 = epochMs(day, 10, 8)
        val t1015 = epochMs(day, 10, 15)
        val t1020 = epochMs(day, 10, 20)
        val t1025 = epochMs(day, 10, 25)

        val allEvents = listOf(
            RawUsageEvent(t1000, RawUsageEventType.SCREEN_INTERACTIVE),
            RawUsageEvent(t1000 + 1_000L, RawUsageEventType.KEYGUARD_HIDDEN),
            RawUsageEvent(t1008, RawUsageEventType.ACTIVITY_RESUMED, "com.android.chrome"),
            RawUsageEvent(t1020, RawUsageEventType.SCREEN_NON_INTERACTIVE)
        )

        // Sync #1 at 10:15
        val sync1 = UsageEventsReconstructor.reconstruct(allEvents, epochMs(day, 9, 0), t1015, vnZone)
        assertEquals(1, sync1.screenSessions.size)
        assertEquals(t1000, sync1.screenSessions[0].startedAtMs)
        assertEquals(t1015, sync1.screenSessions[0].endedAtMs)

        // Sync #2 at 10:25: baseWindowStart = 10:05, crossing screen session started at 10:00 -> pull back to 10:00
        val baseStart = t1015 - 10L * 60_000L
        val crossingStart = sync1.screenSessions.filter { it.startedAtMs < baseStart && it.endedAtMs > baseStart }
            .minOfOrNull { it.startedAtMs } ?: baseStart
        val effectiveStart = minOf(baseStart, crossingStart)
        assertEquals(t1000, effectiveStart)

        val sync2 = UsageEventsReconstructor.reconstruct(allEvents, effectiveStart, t1025, vnZone)
        // Simulate overlap deletion WHERE endedAtMs > effectiveStart AND startedAtMs <= t1025
        val remaining = sync1.screenSessions.filterNot { it.endedAtMs > effectiveStart && it.startedAtMs <= t1025 } + sync2.screenSessions
        assertEquals(1, remaining.size)
        assertEquals(20L * 60L, remaining[0].durationSeconds)
    }

    @Test
    fun pulseEngine_dominantGroupStaysInferredWhenMixedAndCarriesTargetAppLabel() {
        val today = "2026-12-06"
        val nowMs = epochMs(today, 18, 0)
        val sessions = listOf(
            ObservedAppSession("a1", "com.google.android.youtube", "YouTube", today, epochMs(today, 10, 0), epochMs(today, 10, 30), 1800L),
            ObservedAppSession("a2", "com.duolingo", "Duolingo", today, epochMs(today, 11, 0), epochMs(today, 11, 20), 1200L),
            // 7-day-only uncategorized app (yesterday)
            ObservedAppSession("a3", "com.example.foo", "Foo App", "2026-12-05", epochMs("2026-12-05", 15, 0), epochMs("2026-12-05", 15, 20), 1200L)
        )
        // Only YouTube is USER_CONFIRMED; Duolingo is SYSTEM_INFERRED (both in LEARNING_READING)
        val rules = mapOf(
            "com.google.android.youtube" to AppCategoryClassifier.applyUserOverride(
                "com.google.android.youtube", "YouTube", ObservedGroup.LEARNING_READING, nowMs = nowMs
            )
        )
        val report = ZeroInputPulseEngine.buildReport(
            appSessions = sessions,
            screenSessions = emptyList(),
            rules = rules,
            syncWindows = emptyList(),
            ledgerRecords = emptyList(),
            todayDateLocal = today,
            nowEpochMs = nowMs,
            zoneId = vnZone,
            hasUsagePermission = true,
            observationEnabled = true,
            locale = AppLocale.EN
        )
        val dominant = report.notablePatterns.firstOrNull { it.id == "dominant_group_today" }
        assertNotNull(dominant)
        assertEquals(ObservationDataType.INFERRED, dominant?.dataType)
        assertEquals("com.example.foo", report.suggestion?.targetPackageName)
        assertEquals("Foo App", report.suggestion?.targetAppLabel)
    }
}
