package com.timewallet.mvp.domain.observation

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/**
 * Bộ dựng phiên quan sát thuần Kotlin (deterministic, kiểm thử được trên JVM không cần Android SDK).
 *
 * Quy tắc an toàn & chống bịa dữ liệu:
 * - Ghép `ACTIVITY_RESUMED` với `ACTIVITY_PAUSED` / `ACTIVITY_STOPPED` / `SCREEN_NON_INTERACTIVE` / `DEVICE_SHUTDOWN`
 *   hoặc `ACTIVITY_RESUMED` của app khác.
 * - Giới hạn phiên treo (orphan cap) khi OS không ghi nhận sự kiện đóng (vd: crash, tắt nguồn đột ngột).
 * - Tự động cắt phiên vắt qua 00:00 thành các lát theo đúng `dateLocal` và `ZoneId`.
 * - Lọc nhiễu hệ thống (launcher, systemui, màn hình khóa) khỏi thời lượng ứng dụng nội dung.
 * - Phát hiện khoảng trống dữ liệu (`OS_RETENTION_GAP`) nếu OS đã xóa bộ đệm sự kiện trước mốc yêu cầu.
 */
object UsageEventsReconstructor {

    const val DEFAULT_MIN_SESSION_MS: Long = 3_000L
    const val DEFAULT_MAX_ORPHAN_APP_SESSION_MS: Long = 90L * 60_000L
    const val DEFAULT_MAX_ORPHAN_SCREEN_SESSION_MS: Long = 120L * 60_000L
    const val DEFAULT_RETENTION_GAP_THRESHOLD_MS: Long = 12L * 3_600_000L

    val DEFAULT_IGNORED_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.launcher",
        "com.android.launcher2",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oppo.launcher",
        "com.coloros.launcher",
        "com.huawei.android.launcher",
        "com.oneplus.launcher",
        "com.vivo.launcher",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.ldmnq.launcher3"
    )

    data class ReconstructionResult(
        val appSessions: List<ObservedAppSession>,
        val screenSessions: List<ObservedScreenSession>,
        val retentionGap: ObservationGap?,
        val earliestEventMs: Long?,
        val latestEventMs: Long?
    )

    fun reconstruct(
        rawEvents: List<RawUsageEvent>,
        windowStartMs: Long,
        windowEndMs: Long,
        zoneId: ZoneId,
        labelResolver: (String) -> String = { pkg -> fallbackAppLabel(pkg) },
        ignoredPackages: Set<String> = DEFAULT_IGNORED_PACKAGES,
        minSessionMs: Long = DEFAULT_MIN_SESSION_MS,
        maxOrphanAppSessionMs: Long = DEFAULT_MAX_ORPHAN_APP_SESSION_MS,
        maxOrphanScreenSessionMs: Long = DEFAULT_MAX_ORPHAN_SCREEN_SESSION_MS
    ): ReconstructionResult {
        if (windowEndMs <= windowStartMs) {
            return ReconstructionResult(emptyList(), emptyList(), null, null, null)
        }
        val sorted = rawEvents
            .filter { it.timestampMs in windowStartMs..windowEndMs }
            .sortedWith(compareBy<RawUsageEvent> { it.timestampMs }.thenBy { eventOrder(it.type) })

        if (sorted.isEmpty()) {
            return ReconstructionResult(emptyList(), emptyList(), null, null, null)
        }

        val earliest = sorted.first().timestampMs
        val latest = sorted.last().timestampMs

        // Nếu yêu cầu đồng bộ khoảng dài (> 24h) nhưng sự kiện sớm nhất OS trả về trễ hơn mốc đầu > 12h,
        // đánh dấu khả năng OS đã cắt bớt lịch sử (rolling buffer) để hiển thị minh bạch cho người dùng.
        val retentionGap = if ((windowEndMs - windowStartMs) >= 24L * 3_600_000L &&
            (earliest - windowStartMs) >= DEFAULT_RETENTION_GAP_THRESHOLD_MS
        ) {
            ObservationGap(
                startMs = windowStartMs,
                endMs = earliest,
                status = ObservationSyncStatus.OS_RETENTION_GAP,
                reasonVi = "Hệ thống Android không còn giữ sự kiện sử dụng trước mốc này.",
                reasonEn = "Android no longer retained raw usage events before this point."
            )
        } else {
            null
        }

        val rawScreenSlices = mutableListOf<ObservedScreenSession>()
        val rawAppSlices = mutableListOf<ObservedAppSession>()

        var activeScreenStartMs: Long? = null
        var activeScreenUnlocked = false
        var currentScreenId: String? = null

        var activeAppPkg: String? = null
        var activeAppStartMs: Long? = null

        fun closeApp(endMs: Long) {
            val pkg = activeAppPkg ?: return
            val startMs = activeAppStartMs ?: return
            activeAppPkg = null
            activeAppStartMs = null
            if (pkg.isBlank() || pkg in ignoredPackages) return
            val boundedEnd = min(endMs, startMs + maxOrphanAppSessionMs)
            if (boundedEnd - startMs < minSessionMs) return
            val label = labelResolver(pkg).ifBlank { fallbackAppLabel(pkg) }
            splitAcrossMidnight(startMs, boundedEnd, zoneId).forEach { (dateStr, sMs, eMs) ->
                val durSecs = ((eMs - sMs) + 500L) / 1000L
                if (durSecs > 0L) {
                    rawAppSlices += ObservedAppSession(
                        id = "obs_app_${pkg}_${sMs}_${eMs}",
                        packageName = pkg,
                        appLabel = label,
                        dateLocal = dateStr,
                        startedAtMs = sMs,
                        endedAtMs = eMs,
                        durationSeconds = durSecs,
                        screenSessionId = currentScreenId
                    )
                }
            }
        }

        fun closeScreen(endMs: Long) {
            val startMs = activeScreenStartMs ?: return
            val wasUnlocked = activeScreenUnlocked
            activeScreenStartMs = null
            activeScreenUnlocked = false
            currentScreenId = null
            val boundedEnd = min(endMs, startMs + maxOrphanScreenSessionMs)
            if (boundedEnd - startMs < minSessionMs) return
            splitAcrossMidnight(startMs, boundedEnd, zoneId).forEach { (dateStr, sMs, eMs) ->
                val durSecs = ((eMs - sMs) + 500L) / 1000L
                if (durSecs > 0L) {
                    rawScreenSlices += ObservedScreenSession(
                        id = "obs_scr_${sMs}_${eMs}",
                        dateLocal = dateStr,
                        startedAtMs = sMs,
                        endedAtMs = eMs,
                        durationSeconds = durSecs,
                        unlocked = wasUnlocked
                    )
                }
            }
        }

        for (ev in sorted) {
            when (ev.type) {
                RawUsageEventType.SCREEN_INTERACTIVE -> {
                    if (activeScreenStartMs == null) {
                        activeScreenStartMs = ev.timestampMs
                        activeScreenUnlocked = false
                        currentScreenId = "obs_scr_${ev.timestampMs}"
                    }
                }
                RawUsageEventType.KEYGUARD_HIDDEN -> {
                    if (activeScreenStartMs == null) {
                        activeScreenStartMs = ev.timestampMs
                        currentScreenId = "obs_scr_${ev.timestampMs}"
                    }
                    activeScreenUnlocked = true
                }
                RawUsageEventType.ACTIVITY_RESUMED -> {
                    val pkg = ev.packageName.trim()
                    if (activeScreenStartMs == null) {
                        activeScreenStartMs = ev.timestampMs
                        activeScreenUnlocked = true
                        currentScreenId = "obs_scr_${ev.timestampMs}"
                    } else if (pkg.isNotEmpty() && pkg !in ignoredPackages) {
                        activeScreenUnlocked = true
                    }
                    if (activeAppPkg != null && activeAppPkg != pkg) {
                        closeApp(ev.timestampMs)
                    }
                    if (pkg.isNotEmpty() && pkg !in ignoredPackages && activeAppPkg == null) {
                        activeAppPkg = pkg
                        activeAppStartMs = ev.timestampMs
                    }
                }
                RawUsageEventType.ACTIVITY_PAUSED, RawUsageEventType.ACTIVITY_STOPPED -> {
                    val pkg = ev.packageName.trim()
                    if (activeAppPkg != null && (pkg.isEmpty() || pkg == activeAppPkg)) {
                        closeApp(ev.timestampMs)
                    }
                }
                RawUsageEventType.SCREEN_NON_INTERACTIVE, RawUsageEventType.DEVICE_SHUTDOWN -> {
                    closeApp(ev.timestampMs)
                    closeScreen(ev.timestampMs)
                }
                RawUsageEventType.DEVICE_STARTUP -> {
                    // Nếu còn phiên treo trước khi reboot, đóng an toàn tối đa ở mốc bắt đầu + cap chứ không kéo qua thời gian tắt máy.
                    if (activeAppPkg != null && activeAppStartMs != null) {
                        closeApp(min(ev.timestampMs, activeAppStartMs!! + 5L * 60_000L))
                    }
                    if (activeScreenStartMs != null) {
                        closeScreen(min(ev.timestampMs, activeScreenStartMs!! + 5L * 60_000L))
                    }
                }
            }
        }

        // Đóng các phiên còn mở tại biên `windowEndMs` (khi người dùng đang dùng máy tại thời điểm sync).
        closeApp(windowEndMs)
        closeScreen(windowEndMs)

        return ReconstructionResult(
            appSessions = mergeAdjacentAppSessions(rawAppSlices),
            screenSessions = rawScreenSlices.sortedBy { it.startedAtMs },
            retentionGap = retentionGap,
            earliestEventMs = earliest,
            latestEventMs = latest
        )
    }

    /**
     * Gộp các lát siêu nhỏ của cùng 1 app cách nhau <= 10 giây trong cùng 1 ngày (ví dụ xoay màn hình hoặc chuyển activity nội bộ).
     */
    private fun mergeAdjacentAppSessions(sessions: List<ObservedAppSession>): List<ObservedAppSession> {
        if (sessions.size <= 1) return sessions.sortedBy { it.startedAtMs }
        val sorted = sessions.sortedBy { it.startedAtMs }
        val out = mutableListOf<ObservedAppSession>()
        for (cur in sorted) {
            val prev = out.lastOrNull()
            if (prev != null &&
                prev.packageName == cur.packageName &&
                prev.dateLocal == cur.dateLocal &&
                cur.startedAtMs - prev.endedAtMs in 0L..10_000L
            ) {
                val mergedEnd = max(prev.endedAtMs, cur.endedAtMs)
                val mergedDur = ((mergedEnd - prev.startedAtMs) + 500L) / 1000L
                out[out.lastIndex] = prev.copy(
                    id = "obs_app_${prev.packageName}_${prev.startedAtMs}_${mergedEnd}",
                    endedAtMs = mergedEnd,
                    durationSeconds = mergedDur
                )
            } else {
                out += cur
            }
        }
        return out
    }

    internal fun splitAcrossMidnight(
        startMs: Long,
        endMs: Long,
        zoneId: ZoneId
    ): List<Triple<String, Long, Long>> {
        if (endMs <= startMs) return emptyList()
        val result = mutableListOf<Triple<String, Long, Long>>()
        var cursor = startMs
        while (cursor < endMs) {
            val localDate: LocalDate = Instant.ofEpochMilli(cursor).atZone(zoneId).toLocalDate()
            val nextMidnightMs = localDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val sliceEnd = min(endMs, nextMidnightMs)
            if (sliceEnd > cursor) {
                result += Triple(localDate.toString(), cursor, sliceEnd)
            }
            cursor = if (sliceEnd > cursor) sliceEnd else break
        }
        return result
    }

    fun fallbackAppLabel(packageName: String): String {
        val last = packageName.substringAfterLast('.').trim()
        if (last.isEmpty()) return packageName
        return last.replaceFirstChar { it.uppercaseChar() }
    }

    private fun eventOrder(type: RawUsageEventType): Int = when (type) {
        RawUsageEventType.DEVICE_STARTUP -> 0
        RawUsageEventType.SCREEN_INTERACTIVE -> 1
        RawUsageEventType.KEYGUARD_HIDDEN -> 2
        RawUsageEventType.ACTIVITY_PAUSED -> 3
        RawUsageEventType.ACTIVITY_STOPPED -> 4
        RawUsageEventType.ACTIVITY_RESUMED -> 5
        RawUsageEventType.SCREEN_NON_INTERACTIVE -> 6
        RawUsageEventType.DEVICE_SHUTDOWN -> 7
    }
}
