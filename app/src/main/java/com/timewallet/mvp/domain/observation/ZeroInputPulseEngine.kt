package com.timewallet.mvp.domain.observation

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ObservedAppSummary(
    val packageName: String,
    val appLabel: String,
    val group: ObservedGroup,
    val classificationSource: ClassificationSource,
    val durationSeconds: Long,
    val sessionCount: Int
)

data class ObservedGroupSummary(
    val group: ObservedGroup,
    val durationSeconds: Long,
    val sharePercent: Int,
    val apps: List<ObservedAppSummary>
)

data class TodayPulseSummary(
    val dateLocal: String,
    val observedPhoneSeconds: Long,
    val pickupCount: Int,
    val shortPickupCount: Int,
    val confirmedLedgerSeconds: Long,
    val plannedSeconds: Long,
    val offPhoneUnobservedSeconds: Long,
    val groupBreakdowns: List<ObservedGroupSummary>,
    val topApps: List<ObservedAppSummary>
)

data class WeekOverWeekComparison(
    val current7dSeconds: Long,
    val prior7dSeconds: Long,
    val deltaSeconds: Long,
    val deltaPercent: Int?,
    val currentDaysWithData: Int,
    val priorDaysWithData: Int,
    val avgDailyPickupsCurrent: Int,
    val avgDailyPickupsPrior: Int,
    val topGrowingGroup: ObservedGroup?,
    val topGrowingDeltaSeconds: Long,
    val topShrinkingGroup: ObservedGroup?,
    val topShrinkingDeltaSeconds: Long,
    val headline: String,
    val detail: String
)

data class NotableBehaviorInsight(
    val id: String,
    val dataType: ObservationDataType,
    val headline: String,
    val detail: String,
    val sourceEvidence: String
)

data class PlanVsRealityItem(
    val planTitle: String,
    val planTimeRange: String,
    val planDurationSeconds: Long,
    val observedOverlapSeconds: Long,
    val topOverlapAppLabel: String?,
    val topOverlapGroup: ObservedGroup?,
    val note: String
)

data class ActionableSuggestion(
    val title: String,
    val detail: String,
    val actionLabel: String?,
    val targetPackageName: String? = null,
    val targetAppLabel: String? = null
)

data class ZeroInputPulseReport(
    val generatedAtMs: Long,
    val observationEnabled: Boolean,
    val hasUsagePermission: Boolean,
    val lastSyncedAtMs: Long?,
    val today: TodayPulseSummary,
    val weekComparison: WeekOverWeekComparison,
    val notablePatterns: List<NotableBehaviorInsight>,
    val planVsReality: List<PlanVsRealityItem>,
    val suggestion: ActionableSuggestion?,
    val missingDataNotices: List<String>,
    val observationScopeNote: String
)

/**
 * Động cơ tổng hợp mật độ thông tin cao — 100% cục bộ, KHÔNG phụ thuộc LLM, KHÔNG fabricated data.
 *
 * Trả lời trực tiếp 5 câu hỏi ngay khi mở Wally:
 * 1. Hôm nay thời gian đã đi đâu?
 * 2. Tuần này khác tuần trước thế nào?
 * 3. Có hành vi hoặc xu hướng nào đáng chú ý?
 * 4. Thực tế khác kế hoạch như thế nào?
 * 5. Điều gì có thể cải thiện?
 */
object ZeroInputPulseEngine {

    private val hmFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun buildReport(
        appSessions: List<ObservedAppSession>,
        screenSessions: List<ObservedScreenSession>,
        rules: Map<String, AppCategoryRule>,
        syncWindows: List<ObservationSyncWindow>,
        ledgerRecords: List<LedgerRecord>,
        todayDateLocal: String,
        nowEpochMs: Long,
        zoneId: ZoneId,
        hasUsagePermission: Boolean,
        observationEnabled: Boolean,
        locale: AppLocale = AppLocale.VI
    ): ZeroInputPulseReport {
        val todayDate = runCatching { LocalDate.parse(todayDateLocal) }.getOrElse {
            Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        }
        val todayStr = todayDate.toString()

        fun resolveRule(pkg: String, label: String): AppCategoryRule {
            val existing = rules[pkg]
            return AppCategoryClassifier.resolve(
                packageName = pkg,
                appLabel = label,
                androidCategory = existing?.androidCategory ?: AppCategoryClassifier.ANDROID_CATEGORY_UNDEFINED,
                existingRule = existing,
                nowMs = nowEpochMs
            )
        }

        // --- 1. Hôm nay thời gian đã đi đâu? ---
        val todayAppSessions = appSessions.filter { it.dateLocal == todayStr && it.durationSeconds > 0L }
        val todayScreenSessions = screenSessions.filter { it.dateLocal == todayStr && it.durationSeconds > 0L }
        val observedPhoneSecs = todayAppSessions.sumOf { it.durationSeconds }
        val pickupCount = todayScreenSessions.count { it.unlocked }.let { unlocked ->
            if (unlocked > 0) unlocked else todayScreenSessions.size
        }
        val shortPickupCount = todayScreenSessions.count { it.durationSeconds < 120L }

        val byPkgToday = todayAppSessions.groupBy { it.packageName }.map { (pkg, list) ->
            val label = list.last().appLabel
            val rule = resolveRule(pkg, label)
            ObservedAppSummary(
                packageName = pkg,
                appLabel = rule.appLabel,
                group = rule.group,
                classificationSource = rule.source,
                durationSeconds = list.sumOf { it.durationSeconds },
                sessionCount = list.size
            )
        }.sortedByDescending { it.durationSeconds }

        val groupBreakdowns = byPkgToday.groupBy { it.group }.map { (grp, apps) ->
            val secs = apps.sumOf { it.durationSeconds }
            val pct = if (observedPhoneSecs > 0L) ((secs * 100.0) / observedPhoneSecs).roundToInt() else 0
            ObservedGroupSummary(
                group = grp,
                durationSeconds = secs,
                sharePercent = pct,
                apps = apps.sortedByDescending { it.durationSeconds }
            )
        }.sortedByDescending { it.durationSeconds }

        val confirmedLedgerSecs = ledgerRecords
            .filter { !it.isCancelled && !it.isNeedsReconciliation && it.layer != TimeLayer.PLANNED }
            .sumOf { r ->
                LedgerAnalyticsCalculator.recordActualSecondsInDateRange(
                    record = r,
                    from = todayDate,
                    to = todayDate,
                    nowEpochMs = nowEpochMs,
                    zoneId = zoneId
                )
            }
        val plannedTodayRecords = ledgerRecords.filter {
            !it.isCancelled &&
                (it.layer == TimeLayer.PLANNED || it.status.equals("PLANNED", ignoreCase = true)) &&
                it.date == todayStr
        }
        val plannedSecs = plannedTodayRecords.sumOf { max(0L, it.durationSeconds) }

        val dayStartMs = todayDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val elapsedTodaySecs = max(0L, (nowEpochMs - dayStartMs) / 1000L).coerceAtMost(86_400L)
        val offPhoneUnobservedSecs = max(0L, elapsedTodaySecs - observedPhoneSecs)

        val todaySummary = TodayPulseSummary(
            dateLocal = todayStr,
            observedPhoneSeconds = observedPhoneSecs,
            pickupCount = pickupCount,
            shortPickupCount = shortPickupCount,
            confirmedLedgerSeconds = confirmedLedgerSecs,
            plannedSeconds = plannedSecs,
            offPhoneUnobservedSeconds = offPhoneUnobservedSecs,
            groupBreakdowns = groupBreakdowns,
            topApps = byPkgToday.take(8)
        )

        // --- 2. Tuần này khác tuần trước thế nào? (7 ngày gần nhất vs 7 ngày trước đó) ---
        val curStart = todayDate.minusDays(6)
        val priorStart = todayDate.minusDays(13)
        val priorEnd = todayDate.minusDays(7)

        val curDates = (0L..6L).map { curStart.plusDays(it).toString() }.toSet()
        val priorDates = (0L..6L).map { priorStart.plusDays(it).toString() }.toSet()

        val curWeekSessions = appSessions.filter { it.dateLocal in curDates && it.durationSeconds > 0L }
        val priorWeekSessions = appSessions.filter { it.dateLocal in priorDates && it.durationSeconds > 0L }
        val curWeekScreens = screenSessions.filter { it.dateLocal in curDates && it.durationSeconds > 0L }
        val priorWeekScreens = screenSessions.filter { it.dateLocal in priorDates && it.durationSeconds > 0L }

        val cur7dSecs = curWeekSessions.sumOf { it.durationSeconds }
        val prior7dSecs = priorWeekSessions.sumOf { it.durationSeconds }
        val curDaysWithData = curWeekSessions.map { it.dateLocal }.toSet().size
        val priorDaysWithData = priorWeekSessions.map { it.dateLocal }.toSet().size
        val deltaSecs = cur7dSecs - prior7dSecs
        val deltaPct = if (prior7dSecs >= 600L) ((deltaSecs * 100.0) / prior7dSecs).roundToInt() else null

        val avgPickupsCur = if (curDaysWithData > 0) (curWeekScreens.size.toDouble() / curDaysWithData).roundToInt() else 0
        val avgPickupsPrior = if (priorDaysWithData > 0) (priorWeekScreens.size.toDouble() / priorDaysWithData).roundToInt() else 0

        val curByGroup = curWeekSessions.groupBy { resolveRule(it.packageName, it.appLabel).group }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val priorByGroup = priorWeekSessions.groupBy { resolveRule(it.packageName, it.appLabel).group }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        val allGroups = (curByGroup.keys + priorByGroup.keys).toSet()
        val groupDeltas = allGroups.map { g -> g to ((curByGroup[g] ?: 0L) - (priorByGroup[g] ?: 0L)) }
        val topGrow = groupDeltas.filter { it.second >= 600L }.maxByOrNull { it.second }
        val topShrink = groupDeltas.filter { it.second <= -600L }.minByOrNull { it.second }

        val (weekHeadline, weekDetail) = when {
            curDaysWithData == 0 -> locale.tr(
                "Chưa có dữ liệu quan sát 7 ngày gần đây.",
                "No observed phone data in the last 7 days yet."
            ) to locale.tr(
                "Khi bật quyền Usage Access, Wally sẽ tự tổng hợp theo ngày và tuần mà không cần bạn nhập tay.",
                "Once Usage Access is enabled, Wally summarizes days and weeks automatically with zero manual entry."
            )
            priorDaysWithData == 0 -> locale.tr(
                "7 ngày gần nhất: ${fmtDur(cur7dSecs, locale)} trên điện thoại ($curDaysWithData/7 ngày có dữ liệu).",
                "Last 7 days: ${fmtDur(cur7dSecs, locale)} on phone ($curDaysWithData/7 days with data)."
            ) to locale.tr(
                "Chưa đủ lịch sử tuần trước (${priorStart}–${priorEnd}) để so sánh chênh lệch tuần-qua-tuần.",
                "Not enough prior-week history (${priorStart}–${priorEnd}) yet for a week-over-week comparison."
            )
            else -> {
                val dirVi = if (deltaSecs >= 0L) "tăng" else "giảm"
                val dirEn = if (deltaSecs >= 0L) "up" else "down"
                val pctPart = deltaPct?.let { " (${if (it >= 0) "+" else ""}$it%)" }.orEmpty()
                val h = locale.tr(
                    "7 ngày qua ${dirVi} ${fmtDur(abs(deltaSecs), locale)}$pctPart so với 7 ngày trước.",
                    "Last 7 days ${dirEn} ${fmtDur(abs(deltaSecs), locale)}$pctPart vs the prior 7 days."
                )
                val dParts = mutableListOf<String>()
                dParts += locale.tr(
                    "Tuần này: ${fmtDur(cur7dSecs, locale)} ($curDaysWithData ngày) · Tuần trước: ${fmtDur(prior7dSecs, locale)} ($priorDaysWithData ngày).",
                    "This week: ${fmtDur(cur7dSecs, locale)} ($curDaysWithData d) · Prior week: ${fmtDur(prior7dSecs, locale)} ($priorDaysWithData d)."
                )
                if (topGrow != null) {
                    dParts += locale.tr(
                        "Tăng nhiều nhất: ${topGrow.first.localizedLabel(locale)} (+${fmtDur(topGrow.second, locale)}).",
                        "Biggest increase: ${topGrow.first.localizedLabel(locale)} (+${fmtDur(topGrow.second, locale)})."
                    )
                }
                if (topShrink != null) {
                    dParts += locale.tr(
                        "Giảm nhiều nhất: ${topShrink.first.localizedLabel(locale)} (-${fmtDur(abs(topShrink.second), locale)}).",
                        "Biggest drop: ${topShrink.first.localizedLabel(locale)} (-${fmtDur(abs(topShrink.second), locale)})."
                    )
                }
                h to dParts.joinToString(" ")
            }
        }

        val weekComparison = WeekOverWeekComparison(
            current7dSeconds = cur7dSecs,
            prior7dSeconds = prior7dSecs,
            deltaSeconds = deltaSecs,
            deltaPercent = deltaPct,
            currentDaysWithData = curDaysWithData,
            priorDaysWithData = priorDaysWithData,
            avgDailyPickupsCurrent = avgPickupsCur,
            avgDailyPickupsPrior = avgPickupsPrior,
            topGrowingGroup = topGrow?.first,
            topGrowingDeltaSeconds = topGrow?.second ?: 0L,
            topShrinkingGroup = topShrink?.first,
            topShrinkingDeltaSeconds = topShrink?.second ?: 0L,
            headline = weekHeadline,
            detail = weekDetail
        )

        // --- 3. Hành vi hoặc xu hướng đáng chú ý (mọi nhận xét đều có căn cứ truy xuất được) ---
        val patterns = mutableListOf<NotableBehaviorInsight>()

        // 3a. Phân mảnh sự chú ý (nhiều phiên ngắn < 2 phút)
        if (pickupCount >= 6 && shortPickupCount * 2 >= pickupCount) {
            val shortPct = ((shortPickupCount * 100.0) / pickupCount).roundToInt()
            patterns += NotableBehaviorInsight(
                id = "fragmentation_today",
                dataType = ObservationDataType.OBSERVED,
                headline = locale.tr(
                    "Cầm máy phân mảnh: $shortPickupCount/$pickupCount phiên hôm nay dưới 2 phút ($shortPct%).",
                    "Fragmented phone checks: $shortPickupCount/$pickupCount sessions today lasted under 2 min ($shortPct%)."
                ),
                detail = locale.tr(
                    "Nhiều lần mở máy ngắn thường cắt ngang mạch tập trung dù tổng thời lượng nhìn không quá cao.",
                    "Frequent brief pickups often interrupt focus even when total screen time looks modest."
                ),
                sourceEvidence = locale.tr(
                    "Nguồn: $pickupCount phiên màn hình quan sát ngày $todayStr.",
                    "Source: $pickupCount observed screen sessions on $todayStr."
                )
            )
        }

        // 3b. Dùng điện thoại khuya (23:00–04:59) trong 7 ngày gần nhất
        val lateNightSessions = curWeekSessions.filter { s ->
            val hour = Instant.ofEpochMilli(s.startedAtMs).atZone(zoneId).hour
            hour >= 23 || hour < 5
        }
        val lateNightSecs = lateNightSessions.sumOf { it.durationSeconds }
        if (lateNightSecs >= 20L * 60L) {
            val lateDays = lateNightSessions.map { it.dateLocal }.toSet().size
            val topLateApp = lateNightSessions.groupBy { it.appLabel }
                .maxByOrNull { (_, list) -> list.sumOf { it.durationSeconds } }?.key
            patterns += NotableBehaviorInsight(
                id = "late_night_7d",
                dataType = ObservationDataType.OBSERVED,
                headline = locale.tr(
                    "Dùng điện thoại khuya (23:00–05:00): ${fmtDur(lateNightSecs, locale)} trong $lateDays ngày qua.",
                    "Late-night phone use (23:00–05:00): ${fmtDur(lateNightSecs, locale)} across $lateDays recent day(s)."
                ),
                detail = if (topLateApp != null) {
                    locale.tr(
                        "Ứng dụng xuất hiện nhiều nhất khung giờ khuya là $topLateApp.",
                        "Most frequent late-night app observed: $topLateApp."
                    )
                } else {
                    locale.tr("Ghi nhận từ các phiên mở màn hình sau 23:00.", "Observed from screen sessions after 23:00.")
                },
                sourceEvidence = locale.tr(
                    "Nguồn: ${lateNightSessions.size} phiên app quan sát khung 23:00–04:59 ($curStart–$todayStr).",
                    "Source: ${lateNightSessions.size} observed app sessions between 23:00–04:59 ($curStart–$todayStr)."
                )
            )
        }

        // 3c. Nhóm chi phối hôm nay (>= 45% khi tổng >= 30 phút)
        val topGroup = groupBreakdowns.firstOrNull()
        if (topGroup != null && observedPhoneSecs >= 30L * 60L && topGroup.sharePercent >= 45) {
            val topApp = topGroup.apps.firstOrNull()
            val allConfirmedInGroup = topGroup.apps.isNotEmpty() &&
                topGroup.apps.all { it.classificationSource == ClassificationSource.USER_CONFIRMED }
            patterns += NotableBehaviorInsight(
                id = "dominant_group_today",
                dataType = if (allConfirmedInGroup) {
                    ObservationDataType.CONFIRMED
                } else {
                    ObservationDataType.INFERRED
                },
                headline = locale.tr(
                    "${topGroup.group.localizedLabel(locale)} chiếm ${topGroup.sharePercent}% thời gian điện thoại hôm nay (${fmtDur(topGroup.durationSeconds, locale)}).",
                    "${topGroup.group.localizedLabel(locale)} accounts for ${topGroup.sharePercent}% of today's phone time (${fmtDur(topGroup.durationSeconds, locale)})."
                ),
                detail = if (topApp != null) {
                    locale.tr(
                        "Đứng đầu là ${topApp.appLabel} (${fmtDur(topApp.durationSeconds, locale)}). Chạm vào app bên dưới nếu muốn đổi nhóm phân loại.",
                        "Led by ${topApp.appLabel} (${fmtDur(topApp.durationSeconds, locale)}). Tap any app below to recategorize."
                    )
                } else "",
                sourceEvidence = locale.tr(
                    "Nguồn: ${todayAppSessions.size} phiên app quan sát ngày $todayStr.",
                    "Source: ${todayAppSessions.size} observed app sessions on $todayStr."
                )
            )
        }

        // 3d. Phiên liên tục dài nhất hôm nay (>= 40 phút)
        val longestSession = todayAppSessions.maxByOrNull { it.durationSeconds }
        if (longestSession != null && longestSession.durationSeconds >= 40L * 60L && patterns.size < 3) {
            val span = "${formatHm(longestSession.startedAtMs, zoneId)}–${formatHm(longestSession.endedAtMs, zoneId)}"
            patterns += NotableBehaviorInsight(
                id = "longest_session_today",
                dataType = ObservationDataType.OBSERVED,
                headline = locale.tr(
                    "Phiên liên tục dài nhất hôm nay: ${longestSession.appLabel} (${fmtDur(longestSession.durationSeconds, locale)}).",
                    "Longest continuous phone session today: ${longestSession.appLabel} (${fmtDur(longestSession.durationSeconds, locale)})."
                ),
                detail = locale.tr(
                    "Diễn ra liên tục trong khung $span.",
                    "Ran continuously from $span."
                ),
                sourceEvidence = locale.tr("Nguồn: 1 phiên quan sát ($span).", "Source: 1 observed session ($span).")
            )
        }

        // --- 4. Thực tế (Observed) khác Kế hoạch (Planned) như thế nào? ---
        val planVsReality = plannedTodayRecords
            .filter { it.startedAt != null && it.endedAt != null && it.endedAt > it.startedAt }
            .sortedBy { it.startedAt }
            .mapNotNull { plan ->
                val pStart = plan.startedAt!!
                val pEnd = plan.endedAt!!
                val overlaps = todayAppSessions.mapNotNull { s ->
                    val ovStart = max(pStart, s.startedAtMs)
                    val ovEnd = min(pEnd, s.endedAtMs)
                    val ovSecs = (ovEnd - ovStart) / 1000L
                    if (ovSecs >= 30L) s to ovSecs else null
                }
                val totalOvSecs = overlaps.sumOf { it.second }
                val topOv = overlaps.groupBy { it.first.packageName }
                    .mapValues { (_, list) -> list.first().first to list.sumOf { it.second } }
                    .values
                    .maxByOrNull { it.second }
                val topOvRule = topOv?.let { resolveRule(it.first.packageName, it.first.appLabel) }
                val rangeStr = "${formatHm(pStart, zoneId)}–${formatHm(pEnd, zoneId)}"
                val note = when {
                    pStart > nowEpochMs -> locale.tr("Khung kế hoạch sắp diễn ra.", "Upcoming planned block.")
                    totalOvSecs <= 0L -> locale.tr(
                        "Không ghi nhận hoạt động điện thoại trong khung giờ này (có thể bạn làm việc ngoài điện thoại).",
                        "No phone activity observed during this block (likely off-phone / desktop work)."
                    )
                    else -> locale.tr(
                        "Điện thoại hoạt động ${fmtDur(totalOvSecs, locale)} trong khung kế hoạch (nhiều nhất: ${topOvRule?.appLabel ?: ""} · ${topOvRule?.group?.localizedLabel(locale) ?: ""}).",
                        "Phone active for ${fmtDur(totalOvSecs, locale)} during planned block (top: ${topOvRule?.appLabel ?: ""} · ${topOvRule?.group?.localizedLabel(locale) ?: ""})."
                    )
                }
                PlanVsRealityItem(
                    planTitle = plan.title,
                    planTimeRange = rangeStr,
                    planDurationSeconds = max(0L, (pEnd - pStart) / 1000L),
                    observedOverlapSeconds = totalOvSecs,
                    topOverlapAppLabel = topOvRule?.appLabel,
                    topOverlapGroup = topOvRule?.group,
                    note = note
                )
            }

        // --- 5. Một điểm có thể cải thiện (nhẹ nhàng, có hành động ngay, không gây áp lực) ---
        val uncategorizedTopApp = byPkgToday.firstOrNull {
            it.group == ObservedGroup.OTHER && it.classificationSource == ClassificationSource.SYSTEM_INFERRED && it.durationSeconds >= 5L * 60L
        } ?: curWeekSessions
            .groupBy { it.packageName }
            .map { (pkg, list) -> pkg to (list.last().appLabel to list.sumOf { it.durationSeconds }) }
            .sortedByDescending { it.second.second }
            .firstOrNull { (pkg, pair) ->
                val r = resolveRule(pkg, pair.first)
                r.group == ObservedGroup.OTHER && r.source == ClassificationSource.SYSTEM_INFERRED && pair.second >= 10L * 60L
            }
            ?.let { (pkg, pair) ->
                ObservedAppSummary(pkg, pair.first, ObservedGroup.OTHER, ClassificationSource.SYSTEM_INFERRED, pair.second, 1)
            }

        val biggestDriftPlan = planVsReality.filter {
            it.observedOverlapSeconds >= 15L * 60L &&
                (it.topOverlapGroup == ObservedGroup.SOCIAL || it.topOverlapGroup == ObservedGroup.ENTERTAINMENT_VIDEO)
        }.maxByOrNull { it.observedOverlapSeconds }

        val suggestion: ActionableSuggestion? = when {
            uncategorizedTopApp != null -> ActionableSuggestion(
                title = locale.tr(
                    "Phân loại 1 lần cho ${uncategorizedTopApp.appLabel} (${fmtDur(uncategorizedTopApp.durationSeconds, locale)})",
                    "Classify ${uncategorizedTopApp.appLabel} once (${fmtDur(uncategorizedTopApp.durationSeconds, locale)})"
                ),
                detail = locale.tr(
                    "Ứng dụng này đang ở nhóm Chưa phân loại (Suy luận). Chọn nhóm 1 lần và Wally sẽ tự nhớ cho cả quá khứ lẫn tương lai.",
                    "This app is currently Uncategorized (Inferred). Pick a group once and Wally will reuse it automatically."
                ),
                actionLabel = locale.tr("Chọn nhóm", "Choose group"),
                targetPackageName = uncategorizedTopApp.packageName,
                targetAppLabel = uncategorizedTopApp.appLabel
            )
            biggestDriftPlan != null -> ActionableSuggestion(
                title = locale.tr(
                    "Khung ${biggestDriftPlan.planTimeRange} (${biggestDriftPlan.planTitle}) bị xen ${fmtDur(biggestDriftPlan.observedOverlapSeconds, locale)} trên điện thoại",
                    "Planned block ${biggestDriftPlan.planTimeRange} (${biggestDriftPlan.planTitle}) overlapped ${fmtDur(biggestDriftPlan.observedOverlapSeconds, locale)} on phone"
                ),
                detail = locale.tr(
                    "Chủ yếu ở ${biggestDriftPlan.topOverlapAppLabel}. Bạn có thể đặt điện thoại xa tầm tay trong khung giờ này ngày mai.",
                    "Mostly ${biggestDriftPlan.topOverlapAppLabel}. Keeping the phone out of reach during this window may help tomorrow."
                ),
                actionLabel = null
            )
            lateNightSecs >= 30L * 60L -> ActionableSuggestion(
                title = locale.tr(
                    "Giảm cầm máy sau 23:00 (${fmtDur(lateNightSecs, locale)} trong 7 ngày qua)",
                    "Notice late-night screen use after 23:00 (${fmtDur(lateNightSecs, locale)} in the last 7 days)"
                ),
                detail = locale.tr(
                    "Đây là khung giờ dễ kéo dài vô thức nhất trong dữ liệu quan sát tuần này.",
                    "This was the clearest late-evening drift window observed this week."
                ),
                actionLabel = null
            )
            else -> null
        }

        // --- 6. Minh bạch khoảng thiếu dữ liệu & giới hạn quan sát ---
        val missingNotices = mutableListOf<String>()
        if (!observationEnabled) {
            missingNotices += locale.tr(
                "Quan sát tự động đang tắt trong Cài đặt — không có dữ liệu quan sát mới được ghi nhận.",
                "Automatic observation is turned off in Settings — no new observed data is being collected."
            )
        } else if (!hasUsagePermission) {
            missingNotices += locale.tr(
                "Chưa cấp quyền Truy cập dữ liệu sử dụng (Usage Access) — Wally chưa thể quan sát ứng dụng tự động.",
                "Usage Access permission is not granted — Wally cannot observe app usage automatically yet."
            )
        }
        val recentGaps = syncWindows
            .filter { it.status == ObservationSyncStatus.OS_RETENTION_GAP || it.status == ObservationSyncStatus.PERMISSION_MISSING }
            .sortedByDescending { it.windowEndMs }
            .take(2)
        recentGaps.forEach { w ->
            val startStr = Instant.ofEpochMilli(w.windowStartMs).atZone(zoneId).toLocalDate().toString()
            val endStr = Instant.ofEpochMilli(w.windowEndMs).atZone(zoneId).toLocalDate().toString()
            missingNotices += when (w.status) {
                ObservationSyncStatus.OS_RETENTION_GAP -> locale.tr(
                    "Thiếu dữ liệu giai đoạn $startStr – $endStr (Android đã xóa bộ đệm sự kiện trước khi đồng bộ).",
                    "Missing data for $startStr – $endStr (Android pruned raw usage events before sync)."
                )
                ObservationSyncStatus.PERMISSION_MISSING -> locale.tr(
                    "Thiếu dữ liệu giai đoạn $startStr – $endStr do mất quyền Usage Access.",
                    "Missing data for $startStr – $endStr while Usage Access permission was unavailable."
                )
                else -> ""
            }
        }
        val lastSynced = syncWindows.filter { it.status == ObservationSyncStatus.OK }.maxOfOrNull { it.syncedAtMs }

        val scopeNote = locale.tr(
            "Phạm vi quan sát: chỉ phản ánh hoạt động trên điện thoại Android này (${fmtDur(offPhoneUnobservedSecs, locale)} hôm nay nằm ngoài phạm vi điện thoại — không phải thời gian rảnh hay lãng phí).",
            "Observation scope: reflects usage on this Android device only (${fmtDur(offPhoneUnobservedSecs, locale)} today was off-phone — not idle or wasted time)."
        )

        return ZeroInputPulseReport(
            generatedAtMs = nowEpochMs,
            observationEnabled = observationEnabled,
            hasUsagePermission = hasUsagePermission,
            lastSyncedAtMs = lastSynced,
            today = todaySummary,
            weekComparison = weekComparison,
            notablePatterns = patterns.take(3),
            planVsReality = planVsReality,
            suggestion = suggestion,
            missingDataNotices = missingNotices.filter { it.isNotBlank() }.distinct(),
            observationScopeNote = scopeNote
        )
    }

    private fun fmtDur(seconds: Long, locale: AppLocale): String =
        LedgerAnalyticsCalculator.formatCompactDurationSeconds(max(0L, seconds), locale)

    private fun formatHm(epochMs: Long, zoneId: ZoneId): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(hmFmt)
}
