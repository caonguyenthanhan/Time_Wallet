package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.ActiveTimerSession
import com.timewallet.mvp.domain.model.ActivityReviewNote
import com.timewallet.mvp.domain.model.BudgetPeriod
import com.timewallet.mvp.domain.model.CategoryTimeBudget
import com.timewallet.mvp.domain.model.DailyReviewRecord
import com.timewallet.mvp.domain.model.DailyReviewSnapshot
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.TimeBudgetProgress
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

/**
 * Bộ tổng hợp & trợ lý AI phản tư cho Daily Review (Refinement 03):
 * - Chỉ sử dụng dữ liệu thật từ Sổ cái (Ledger) và Ngân sách (Time Budget) của ngày được chọn.
 * - Tuyệt đối không cộng PLANNED vào thời gian thực tế.
 * - Không tự chấm điểm năng suất, không tự bịa kết quả hoạt động, không tự đổi ngân sách.
 * - Tạo bản tổng kết ngắn và tối đa 2 câu hỏi phản tư từ dữ liệu thật.
 * - Với hoạt động Học tập (LEARN), cung cấp câu hỏi Feynman chuẩn:
 *   “Bạn sẽ giải thích điều vừa học cho người chưa biết như thế nào?”.
 */
object DailyReviewAssistant {

    const val FEYNMAN_QUESTION_VI = DailyReviewSnapshot.FEYNMAN_QUESTION_VI

    /**
     * Tính tiến độ ngân sách tại ngày [targetDateLocal] (ngân sách ngày của ngày đó và ngân sách tuần
     * của tuần chứa ngày đó theo múi giờ [zoneId]).
     */
    fun computeBudgetProgressForDate(
        targetDateLocal: String,
        budgets: List<CategoryTimeBudget>,
        records: List<LedgerRecord>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        activeTimer: ActiveTimerSession? = null
    ): List<TimeBudgetProgress> {
        if (budgets.isEmpty()) return emptyList()

        val targetDate = LocalDate.parse(targetDateLocal)
        val weekMonday = targetDate.with(DayOfWeek.MONDAY)
        val weekSunday = weekMonday.plusDays(6)

        val dayStats = LedgerAnalyticsCalculator.computeDayStats(
            dateLocal = targetDateLocal,
            records = records,
            zoneId = zoneId,
            nowEpochMs = nowEpochMs,
            activeTimer = activeTimer
        )

        val weekStats = (0..6).map { offset ->
            val dStr = weekMonday.plusDays(offset.toLong()).toString()
            if (dStr == targetDateLocal) {
                dayStats
            } else {
                LedgerAnalyticsCalculator.computeDayStats(
                    dateLocal = dStr,
                    records = records,
                    zoneId = zoneId,
                    nowEpochMs = nowEpochMs,
                    activeTimer = activeTimer
                )
            }
        }

        return budgets
            .sortedWith(
                compareByDescending<CategoryTimeBudget> { it.isPriority }
                    .thenBy { it.priorityOrder }
                    .thenBy { it.category.ordinal }
            )
            .map { budget ->
                val cat = budget.category
                when (budget.period) {
                    BudgetPeriod.DAILY -> {
                        val usedTimed = dayStats.categoryBreakdown
                            .firstOrNull { it.category == cat }?.durationSeconds ?: 0L
                        val untimed = dayStats.untimedCategoryBreakdown
                            .firstOrNull { it.category == cat }?.durationSeconds ?: 0L
                        val planned = dayStats.plannedCategoryBreakdown
                            .firstOrNull { it.category == cat }?.durationSeconds ?: 0L

                        TimeBudgetProgress(
                            budget = budget,
                            periodStartDateLocal = targetDateLocal,
                            periodEndDateLocal = targetDateLocal,
                            usedSeconds = usedTimed,
                            targetSeconds = budget.targetSeconds,
                            remainingSeconds = max(0L, budget.targetSeconds - usedTimed),
                            exceededSeconds = max(0L, usedTimed - budget.targetSeconds),
                            deltaSeconds = budget.targetSeconds - usedTimed,
                            untimedNoteSeconds = untimed,
                            plannedSeconds = planned
                        )
                    }

                    BudgetPeriod.WEEKLY -> {
                        val usedTimed = weekStats.sumOf { d ->
                            d.categoryBreakdown.firstOrNull { it.category == cat }?.durationSeconds ?: 0L
                        }
                        val untimed = weekStats.sumOf { d ->
                            d.untimedCategoryBreakdown.firstOrNull { it.category == cat }?.durationSeconds ?: 0L
                        }
                        val planned = weekStats.sumOf { d ->
                            d.plannedCategoryBreakdown.firstOrNull { it.category == cat }?.durationSeconds ?: 0L
                        }

                        TimeBudgetProgress(
                            budget = budget,
                            periodStartDateLocal = weekMonday.toString(),
                            periodEndDateLocal = weekSunday.toString(),
                            usedSeconds = usedTimed,
                            targetSeconds = budget.targetSeconds,
                            remainingSeconds = max(0L, budget.targetSeconds - usedTimed),
                            exceededSeconds = max(0L, usedTimed - budget.targetSeconds),
                            deltaSeconds = budget.targetSeconds - usedTimed,
                            untimedNoteSeconds = untimed,
                            plannedSeconds = planned
                        )
                    }
                }
            }
    }

    /**
     * Xây dựng DailyReviewSnapshot đầy đủ cho ngày [dateLocal] từ dữ liệu thật trong Ledger.
     */
    fun buildSnapshotForDate(
        dateLocal: String,
        records: List<LedgerRecord>,
        budgets: List<CategoryTimeBudget>,
        activityNotes: List<ActivityReviewNote>,
        savedReview: DailyReviewRecord?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        activeTimer: ActiveTimerSession? = null,
        locale: AppLocale = AppLocale.VI
    ): DailyReviewSnapshot {
        val todayLocalStr = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate().toString()
        val dayStats = LedgerAnalyticsCalculator.computeDayStats(
            dateLocal = dateLocal,
            records = records,
            zoneId = zoneId,
            nowEpochMs = nowEpochMs,
            activeTimer = activeTimer
        )
        val budgetProgressList = computeBudgetProgressForDate(
            targetDateLocal = dateLocal,
            budgets = budgets,
            records = records,
            zoneId = zoneId,
            nowEpochMs = nowEpochMs,
            activeTimer = activeTimer
        )

        val dayRecords = records
            .filter { it.date == dateLocal }
            .sortedBy { it.startedAt ?: it.createdAt }

        val completedActivities = mutableListOf<LedgerRecord>()
        val plannedOrActiveActivities = mutableListOf<LedgerRecord>()

        for (rec in dayRecords) {
            val resolved = rec.resolveLayerAt(nowEpochMs, todayLocalStr)
            if (resolved == TimeLayer.MEASURED ||
                resolved == TimeLayer.REPORTED_TIMED ||
                resolved == TimeLayer.REPORTED_UNTIMED
            ) {
                completedActivities.add(rec)
            } else {
                plannedOrActiveActivities.add(rec)
            }
        }

        val notesMap = activityNotes
            .filter { it.dateLocal == dateLocal || completedActivities.any { r -> r.id == it.recordId } }
            .associateBy { it.recordId }

        val summary = generateFactualSummary(
            dateLocal = dateLocal,
            dayStats = dayStats,
            completedActivities = completedActivities,
            budgetProgressList = budgetProgressList,
            notesMap = notesMap,
            locale = locale
        )

        val questions = generateReflectionQuestions(
            dateLocal = dateLocal,
            dayStats = dayStats,
            completedActivities = completedActivities,
            budgetProgressList = budgetProgressList,
            locale = locale
        )

        return DailyReviewSnapshot(
            dateLocal = dateLocal,
            dayStats = dayStats,
            budgetProgressList = budgetProgressList,
            completedActivities = completedActivities,
            plannedOrActiveActivities = plannedOrActiveActivities,
            activityNotesMap = notesMap,
            generatedSummary = summary,
            generatedQuestions = questions,
            savedReview = savedReview
        )
    }

    /**
     * Tạo bản tổng kết ngắn chỉ dựa trên dữ liệu có thật trong Ledger (không tự bịa kết quả, không chấm điểm).
     */
    fun generateFactualSummary(
        dateLocal: String,
        dayStats: DayLedgerStats,
        completedActivities: List<LedgerRecord>,
        budgetProgressList: List<TimeBudgetProgress>,
        notesMap: Map<String, ActivityReviewNote> = emptyMap(),
        locale: AppLocale = AppLocale.VI
    ): String {
        val timedStr = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.timedSeconds, locale)
        val untimedStr = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.untimedSeconds, locale)
        val untrackedStr = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.untrackedPastSeconds, locale)

        if (completedActivities.isEmpty() && dayStats.timedSeconds == 0L && dayStats.untimedSeconds == 0L) {
            val plannedDur = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.plannedSeconds, locale)
            val plannedNote = if (dayStats.plannedSeconds > 0L) {
                locale.tr(
                    " Có $plannedDur dự kiến (không tính vào thực tế).",
                    " $plannedDur planned (excluded from actuals)."
                )
            } else {
                ""
            }
            return locale.tr(
                "Ngày $dateLocal: Chưa có hoạt động hoàn thành nào được ghi nhận trong Sổ cái (0h có mốc giờ, 0h chưa gắn giờ; chưa ghi nhận quá khứ: $untrackedStr).$plannedNote",
                "Date $dateLocal: No completed activities logged yet (0h timed, 0h untimed; untracked past: $untrackedStr).$plannedNote"
            )
        }

        val titlesPreview = completedActivities
            .map { it.title }
            .distinct()
            .take(4)
            .joinToString(", ")

        val notedCount = completedActivities.count { rec ->
            val n = notesMap[rec.id]
            n != null && (n.outcomeNote.isNotBlank() || n.feynmanExplanation.isNotBlank())
        }

        return buildString {
            append(
                locale.tr(
                    "Ngày $dateLocal: Đã ghi nhận $timedStr có mốc giờ, $untimedStr chưa gắn giờ (tách riêng) và $untrackedStr chưa ghi nhận trong quá khứ.",
                    "Date $dateLocal: Logged $timedStr timed, $untimedStr untimed (kept separate), and $untrackedStr untracked in the past."
                )
            )
            if (titlesPreview.isNotBlank()) {
                append(
                    locale.tr(
                        " Hoạt động đã hoàn thành (${completedActivities.size}): $titlesPreview.",
                        " Completed (${completedActivities.size}): $titlesPreview."
                    )
                )
            }
            if (dayStats.plannedSeconds > 0L) {
                val pDur = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.plannedSeconds, locale)
                append(
                    locale.tr(
                        " Khoảng dự kiến $pDur được giữ riêng, không cộng vào thực tế.",
                        " Planned blocks ($pDur) are kept separate from actual time."
                    )
                )
            }
            if (budgetProgressList.isNotEmpty()) {
                val topBudget = budgetProgressList.first()
                append(
                    locale.tr(
                        " Ngân sách ${topBudget.category.displayName}: đã ghi nhận ${topBudget.recordedSummary(locale)}/${topBudget.targetFormatted(locale)} (${topBudget.combinedDifferenceLabel(locale).lowercase()}).",
                        " ${topBudget.category.localizedName(locale)} budget: logged ${topBudget.recordedSummary(locale)}/${topBudget.targetFormatted(locale)} (${topBudget.combinedDifferenceLabel(locale).lowercase()})."
                    )
                )
            }
            if (notedCount > 0) {
                append(
                    locale.tr(
                        " Bạn đã lưu ghi chú kết quả cho $notedCount/${completedActivities.size} hoạt động.",
                        " Saved reflection notes for $notedCount/${completedActivities.size} activities."
                    )
                )
            }
        }
    }

    /**
     * Sinh tối đa 2 câu hỏi phản tư trung lập, bám sát dữ liệu Ledger thật của ngày [dateLocal].
     */
    fun generateReflectionQuestions(
        dateLocal: String,
        dayStats: DayLedgerStats,
        completedActivities: List<LedgerRecord>,
        budgetProgressList: List<TimeBudgetProgress>,
        locale: AppLocale = AppLocale.VI
    ): List<String> {
        val questions = mutableListOf<String>()

        // Câu hỏi 1: Dựa trên hoạt động/danh mục thực tế đã ghi nhận trong ngày
        val topTimedCat = dayStats.categoryBreakdown.firstOrNull()
        val firstCompleted = completedActivities.firstOrNull()
        when {
            topTimedCat != null -> {
                val catDur = LedgerAnalyticsCalculator.formatCompactDurationSeconds(topTimedCat.durationSeconds, locale)
                questions.add(
                    locale.tr(
                        "Trong $catDur có mốc giờ dành cho ${topTimedCat.category.displayName} ngày $dateLocal, hoạt động nào mang lại kết quả hoặc ý nghĩa rõ rệt nhất với bạn?",
                        "In the $catDur spent on ${topTimedCat.category.localizedName(locale)} on $dateLocal, which session produced the clearest value or progress?"
                    )
                )
            }
            firstCompleted != null -> {
                val recDur = LedgerAnalyticsCalculator.formatCompactDurationSeconds(firstCompleted.durationSeconds, locale)
                questions.add(
                    locale.tr(
                        "Với hoạt động \"${firstCompleted.title}\" ($recDur chưa gắn giờ) ngày $dateLocal, bạn có muốn gắn khung giờ cụ thể hoặc ghi lại kết quả chính đã đạt được không?",
                        "For \"${firstCompleted.title}\" ($recDur untimed) on $dateLocal, would you like to add a specific time block or record its main outcome?"
                    )
                )
            }
            else -> {
                val untrackedDur = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.untrackedPastSeconds.coerceAtLeast(60L), locale)
                questions.add(
                    locale.tr(
                        "Ngày $dateLocal hiện có $untrackedDur quá khứ chưa ghi nhận; đâu là hoạt động chính đã diễn ra mà bạn muốn lưu lại vào Sổ cái?",
                        "On $dateLocal, $untrackedDur of past time is unlogged — what main activity happened that you'd like to capture?"
                    )
                )
            }
        }

        // Câu hỏi 2: Dựa trên ngân sách thật (nếu có) hoặc phần thời gian chưa ghi nhận / cân bằng trong ngày
        val priorityBudget = budgetProgressList.firstOrNull()
        if (priorityBudget != null) {
            questions.add(
                locale.tr(
                    "Ngân sách ${priorityBudget.category.displayName} hiện đã ghi nhận ${priorityBudget.recordedSummary(locale)} / ${priorityBudget.targetFormatted(locale)} (${priorityBudget.combinedDifferenceLabel(locale).lowercase()}); bạn muốn giữ nguyên phân bổ hiện tại hay điều chỉnh kế hoạch cho ngày tiếp theo?",
                    "${priorityBudget.category.localizedName(locale)} budget stands at ${priorityBudget.recordedSummary(locale)} / ${priorityBudget.targetFormatted(locale)} (${priorityBudget.combinedDifferenceLabel(locale).lowercase()}); keep this split or adjust tomorrow's plan?"
                )
            )
        } else if (dayStats.untrackedPastSeconds >= 3600L) {
            val untrackedDur = LedgerAnalyticsCalculator.formatCompactDurationSeconds(dayStats.untrackedPastSeconds, locale)
            questions.add(
                locale.tr(
                    "Trong khoảng $untrackedDur chưa ghi nhận của ngày $dateLocal, phần nào là thời gian nghỉ ngơi tự nhiên và phần nào bạn muốn chủ động theo dõi thêm?",
                    "Within the $untrackedDur unlogged gap on $dateLocal, how much was natural rest vs. time you'd like to track intentionally?"
                )
            )
        } else {
            questions.add(
                locale.tr(
                    "Nhìn lại các hoạt động ngày $dateLocal, điều gì bạn muốn duy trì tương tự vào ngày mai?",
                    "Looking back at $dateLocal, what is one habit or focus block you want to repeat tomorrow?"
                )
            )
        }

        return questions.take(2)
    }
}

