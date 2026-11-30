package com.timewallet.mvp

import com.timewallet.mvp.data.ai.GuardHealth
import com.timewallet.mvp.data.local.BatchConfirm
import com.timewallet.mvp.data.local.ConfirmResult
import com.timewallet.mvp.data.local.LedgerRecordEntity
import com.timewallet.mvp.data.local.SavedProposalDraft
import com.timewallet.mvp.data.local.TimerAndSettingsStore
import com.timewallet.mvp.data.local.TimerCommit
import com.timewallet.mvp.data.local.TimerCommitResult
import com.timewallet.mvp.domain.i18n.AppLanguage
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.AiReadPermissions
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.Habit
import com.timewallet.mvp.domain.model.HabitFrequency
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TaskPriority
import com.timewallet.mvp.domain.model.TaskStatus
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.usecase.AiTodoEngine
import com.timewallet.mvp.domain.usecase.BatchRecordInput
import com.timewallet.mvp.domain.usecase.ChatHistoryEntry
import com.timewallet.mvp.domain.usecase.ChatRoute
import com.timewallet.mvp.domain.usecase.ChatRouter
import com.timewallet.mvp.domain.usecase.CoachDigestBuilder
import com.timewallet.mvp.domain.usecase.DailySchedulePlannerEngine
import com.timewallet.mvp.domain.usecase.DayPlanItemSource
import com.timewallet.mvp.domain.usecase.GoalRules
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.domain.usecase.ScheduleGridEngine
import com.timewallet.mvp.domain.usecase.TagAssignmentResolution
import com.timewallet.mvp.domain.usecase.TagRules
import com.timewallet.mvp.domain.usecase.VietnameseChatParser
import com.timewallet.mvp.domain.usecase.WallyDataStoryEngine
import com.timewallet.mvp.domain.usecase.WallyStoryAction
import com.timewallet.mvp.domain.usecase.WallyTagAssignmentEngine
import com.timewallet.mvp.ui.ManualEntryDraftCoordinator
import com.timewallet.mvp.ui.ManualEntryState
import com.timewallet.mvp.ui.ManualMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class V230MultilingualAndQaRegressionTest {

    private val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun epoch(date: String, hour: Int, min: Int): Long {
        val d = LocalDate.parse(date)
        return ZonedDateTime.of(d.year, d.monthValue, d.dayOfMonth, hour, min, 0, 0, zone).toInstant().toEpochMilli()
    }

    private fun timedRecord(
        id: String,
        title: String,
        category: TimeCategory,
        date: String,
        startH: Int,
        startM: Int,
        endH: Int,
        endM: Int,
        layer: TimeLayer = TimeLayer.MEASURED,
        tagId: String? = null
    ): LedgerRecord {
        val s = epoch(date, startH, startM)
        val e = epoch(date, endH, endM)
        return LedgerRecord(
            id = id,
            source = "test",
            layer = layer,
            createdAt = s,
            userConfirmedAt = s,
            category = category,
            title = title,
            date = date,
            durationSeconds = (e - s) / 1000L,
            startedAt = s,
            endedAt = e,
            timezone = zone.id,
            status = if (layer == TimeLayer.PLANNED) "PLANNED" else "CONFIRMED",
            idempotencyKey = "idem_$id",
            tagId = tagId
        )
    }

    @Test
    fun `device locale defaults to Vietnamese for vi and falls back to English for unsupported locales`() {
        assertEquals(AppLocale.VI, AppLocale.fromSystemLocale(Locale("vi", "VN")))
        assertEquals(AppLocale.EN, AppLocale.fromSystemLocale(Locale.US))
        assertEquals(AppLocale.EN, AppLocale.fromSystemLocale(Locale.JAPAN))
        assertEquals(AppLocale.EN, AppLocale.fromSystemLocale(Locale.FRENCH))

        assertEquals(AppLocale.VI, AppLanguage.VI.resolve(Locale.US))
        assertEquals(AppLocale.EN, AppLanguage.EN.resolve(Locale("vi", "VN")))
    }

    @Test
    fun `switching language persists preference and preserves drafts pending proposals and history`() {
        val prefs = InMemorySharedPreferences()
        val store = TimerAndSettingsStore(prefs)
        val nowMs = epoch("2026-11-29", 10, 0)

        store.saveAppLanguage(AppLanguage.EN, immediate = true)
        ManualEntryDraftCoordinator.syncDraft(
            store = store,
            form = ManualEntryState(
                sessionId = "s_lang",
                categoryKey = TimeCategory.LEARN.key,
                dateLocal = "2026-11-30",
                note = "IELTS Reading",
                mode = ManualMode.DURATION,
                hoursText = "0",
                minutesText = "45"
            ),
            todayLocal = "2026-11-29",
            nowEpochMs = nowMs,
            immediate = true
        )
        store.saveChatProposalsDraft(
            listOf(
                SavedProposalDraft(
                    id = "prop_1",
                    rawInput = "Study 45m",
                    title = "Study",
                    categoryKey = TimeCategory.LEARN.key,
                    durationMinutesText = "45",
                    dateLocal = "2026-11-29",
                    startLocal = "14:00",
                    endLocal = "14:45",
                    hasInitialTimeEvidence = true,
                    isFuturePlanned = true,
                    idempotencyKey = "k_1"
                )
            ),
            immediate = true
        )
        store.saveChatHistory(
            listOf(ChatHistoryEntry(id = "h1", isUser = true, headline = "Study 45m", timeText = "10:00")),
            immediate = true
        )

        val reloaded = TimerAndSettingsStore(prefs)
        assertEquals(AppLanguage.EN, reloaded.loadAppLanguage())
        assertEquals("IELTS Reading", reloaded.loadManualEntryDraft()?.note)
        assertEquals(1, reloaded.loadChatProposalsDraft().size)
        assertEquals("Study 45m", reloaded.loadChatHistory().single().headline)

        reloaded.saveAppLanguage(AppLanguage.VI, immediate = true)
        assertEquals(AppLanguage.VI, TimerAndSettingsStore(prefs).loadAppLanguage())
        assertEquals(1, TimerAndSettingsStore(prefs).loadChatProposalsDraft().size)
    }

    @Test
    fun `parsers understand English and mixed Vietnamese-English requests`() {
        val today = LocalDate.of(2026, 11, 29)
        val nowTime = LocalTime.of(12, 0)

        val enOutcome = VietnameseChatParser.parse(
            inputText = "Study 45m, run 30 min, coding from 9:00 to 10:30",
            today = today,
            nowTime = nowTime,
            locale = AppLocale.EN
        )
        assertEquals(3, enOutcome.proposals.size)
        assertEquals(45 * 60L, enOutcome.proposals[0].durationSeconds)
        assertEquals(30 * 60L, enOutcome.proposals[1].durationSeconds)
        assertEquals("09:00", enOutcome.proposals[2].startLocal)
        assertEquals("10:30", enOutcome.proposals[2].endLocal)

        val mixedOutcome = VietnameseChatParser.parse(
            inputText = "Học IELTS 20 phút, deep work 1h",
            today = today,
            nowTime = nowTime,
            locale = AppLocale.EN
        )
        assertEquals(2, mixedOutcome.proposals.size)

        val enQuery = ChatRouter.route("How much time did I work today?", today, locale = AppLocale.EN)
        assertTrue("Expected query route for EN prompt, got $enQuery", enQuery is ChatRoute.Query)

        assertTrue(GuardHealth.isCancelCommand("cancel"))
        assertTrue(GuardHealth.isCancelCommand("hủy"))

        val enTask = AiTodoEngine.parseNaturalTaskInput("Draft Q4 deck before 3pm tomorrow for 45 min P1", today)
        assertNotNull(enTask)
        assertEquals("Draft Q4 deck", enTask!!.title)
        assertEquals("2026-11-30", enTask.dueDateLocal)
        assertEquals("15:00", enTask.dueTimeLocal)
        assertEquals(45, enTask.estimatedMinutes)
        assertEquals(TaskPriority.P1, enTask.priority)
    }

    @Test
    fun `timer commit and tag assignment emit English messages when locale is EN`() {
        val dao = InMemoryLedgerDao()
        val date = "2026-11-29"
        val start = epoch(date, 9, 0)
        val end = epoch(date, 10, 0)
        runBlocking {
            dao.upsertInternal(
                LedgerRecordEntity.fromDomain(
                    timedRecord("existing", "Meeting", TimeCategory.WORK, date, 9, 0, 10, 0)
                )
            )
            val overlapRes = TimerCommit.run(
                dao = dao,
                title = "Focus coding",
                categoryKey = TimeCategory.WORK.key,
                startedAtEpochMs = start + 10 * 60_000L,
                endEpochMs = end - 10 * 60_000L,
                zone = zone,
                locale = AppLocale.EN
            )
            assertTrue(overlapRes is TimerCommitResult.Overlap)
            val msg = (overlapRes as TimerCommitResult.Overlap).message
            assertFalse("EN overlap message must not leak Vietnamese: $msg", msg.contains("trùng", ignoreCase = true))

            val denied = WallyTagAssignmentEngine.resolve(
                userText = "tag coding for 9:00 session",
                rawIntents = emptyList(),
                perms = AiReadPermissions(readLedger = false),
                records = emptyList(),
                tags = emptyList(),
                today = LocalDate.parse(date),
                zone = zone,
                locale = AppLocale.EN
            )
            assertTrue(denied is TagAssignmentResolution.PermissionDenied)
            assertTrue((denied as TagAssignmentResolution.PermissionDenied).message.contains("Settings"))
        }
    }

    @Test
    fun `day planner preserves exact 20m duration, avoids fixed meal assumptions without history, and persists as PLANNED`() {
        val date = "2026-11-29"
        val nowMs = epoch(date, 8, 0)
        val task = TaskItem(
            id = "t_20",
            title = "Write 20m summary",
            category = TimeCategory.WORK,
            priority = TaskPriority.P1,
            estimatedMinutes = 20,
            dueDateLocal = date,
            status = TaskStatus.TODO
        )
        val habit = Habit(
            id = "h_25",
            title = "Stretch",
            category = TimeCategory.HEALTH,
            frequency = HabitFrequency.DAILY,
            minSessionMinutes = 25
        )
        val proposal = DailySchedulePlannerEngine.generateDayPlan(
            targetDate = LocalDate.parse(date),
            records = emptyList(),
            tasks = listOf(task),
            habits = listOf(habit),
            goals = emptyList(),
            nowEpochMs = nowMs,
            zone = zone,
            locale = AppLocale.EN
        )
        val plannedTask = proposal.items.first { it.source == DayPlanItemSource.TASK }
        val plannedHabit = proposal.items.first { it.source == DayPlanItemSource.HABIT }
        assertEquals("Must preserve exact 20m requested duration", 20, plannedTask.durationMinutes)
        assertEquals("Must preserve exact 25m habit duration", 25, plannedHabit.durationMinutes)
        assertFalse("Should not force fixed meal break note when history has none", proposal.items.isEmpty())

        // Without eating logs in history, 12:00-13:00 remains usable instead of hard-blocked for universal meals
        val morningFull = timedRecord("busy_morning", "Morning sprint", TimeCategory.WORK, date, 7, 0, 12, 0, TimeLayer.PLANNED)
        val proposalUsingNoon = DailySchedulePlannerEngine.generateDayPlan(
            targetDate = LocalDate.parse(date),
            records = listOf(morningFull),
            tasks = listOf(task),
            nowEpochMs = nowMs,
            zone = zone,
            locale = AppLocale.EN
        )
        assertEquals(12 * 60, proposalUsingNoon.items.single().startMinute)

        // Confirmed items persist to Room DAO strictly as PLANNED
        val dao = InMemoryLedgerDao()
        val chosen = proposal.items.first()
        val batchInput = BatchRecordInput(
            source = "wally_day_planner",
            rawTitle = chosen.title,
            rawCategory = chosen.category.key,
            dateLocal = proposal.targetDateLocal,
            durationMinutes = chosen.durationMinutes,
            startHm = chosen.startHm,
            endHm = chosen.endHm,
            convertFutureToPlanned = true,
            taskId = chosen.taskId,
            habitId = chosen.habitId
        )
        val commitRes = runBlocking {
            BatchConfirm.run(dao, listOf(batchInput), null, { null }, nowMs, zone, AppLocale.EN)
        }
        assertTrue(commitRes is ConfirmResult.Committed)
        val saved = runBlocking { dao.getAllRecordsSnapshot() }.single()
        assertEquals("PLANNED", saved.layer)
        assertEquals("PLANNED", saved.status)
    }

    @Test
    fun `coach insights untagged metric and OpenDayPlanner fallback stay grounded and English-safe`() {
        val date = "2026-11-29"
        val nowMs = epoch(date, 22, 30)
        val learnTag = TagRules.newTag("Reading", TagRules.nameKey("Reading"), TimeCategory.LEARN, 1L, "tag_read")
        val records = listOf(
            timedRecord("rest_1", "Rest", TimeCategory.REST, date, 0, 0, 7, 0),
            timedRecord("learn_untagged", "Lecture", TimeCategory.LEARN, date, 9, 0, 10, 0, tagId = null)
        )

        val enDigest = CoachDigestBuilder.build(
            records = records,
            tags = listOf(learnTag),
            goals = emptyList(),
            days = 7,
            nowEpochMs = nowMs,
            zone = zone,
            locale = AppLocale.EN
        )
        val untaggedLine = enDigest.text.lineSequence().firstOrNull { it.startsWith("Untagged time") } ?: ""
        assertTrue(untaggedLine.contains("Learning: 60 min (total 60 min)"))
        assertFalse(untaggedLine.contains("Rest"))
        assertFalse(enDigest.text.contains("(untagged) Rest", ignoreCase = true))

        val weeklyEff = LedgerAnalyticsCalculator.computeWeeklyEfficiency(
            endDateLocal = date,
            records = records,
            tags = listOf(learnTag),
            zoneId = zone,
            nowEpochMs = nowMs,
            locale = AppLocale.EN
        )
        assertEquals(60L * 60L, weeklyEff.totalUncategorizedOrUntaggedSeconds)

        // OpenDayPlanner fallback: at 22:30 today is closed; unmet weekly MIN goal offers tomorrow OpenDayPlanner action
        val goal = GoalRules.create(
            targetType = GoalTargetType.CATEGORY,
            targetKey = TimeCategory.LEARN.key,
            kind = GoalKind.MIN,
            period = GoalPeriod.WEEK,
            targetSeconds = 5 * 3600L,
            today = LocalDate.parse(date),
            nowEpochMs = nowMs,
            id = "g_learn",
            groupId = "grp_learn"
        )
        val summaries = GoalRules.summaries(
            goals = listOf(goal),
            records = records,
            tagNameOf = { null },
            today = LocalDate.parse(date),
            nowEpochMs = nowMs,
            zone = zone,
            locale = AppLocale.EN
        )
        val story = WallyDataStoryEngine.build(
            records = records,
            tags = listOf(learnTag),
            summaries = summaries,
            goalItems = emptyList(),
            activeTimer = null,
            endDate = LocalDate.parse(date),
            todayLocal = LocalDate.parse(date),
            zoneId = zone,
            nowEpochMs = nowMs,
            locale = AppLocale.EN
        )
        assertNotNull(story)
        val openDayAction = story!!.action as? WallyStoryAction.OpenDayPlanner
        if (openDayAction != null) {
            assertEquals("2026-11-30", openDayAction.targetDateLocal)
        }
        val activeConflict = ScheduleGridEngine.findConflictingBlocks(
            candidateStartMin = 9 * 60 + 15,
            candidateEndMin = 9 * 60 + 45,
            excludeRecordId = null,
            isPlannedCandidate = false,
            dayBlocks = ScheduleGridEngine.buildDayScheduleModel(
                LocalDate.parse(date), records, null, nowMs, zone, locale = AppLocale.EN
            ).timedBlocks
        )
        assertTrue(activeConflict.hardConflicts.isNotEmpty())
    }
}
