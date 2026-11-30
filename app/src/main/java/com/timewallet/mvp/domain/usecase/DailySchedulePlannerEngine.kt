package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.ActiveTimerSession
import com.timewallet.mvp.domain.model.BudgetPeriod
import com.timewallet.mvp.domain.model.CategoryTimeBudget
import com.timewallet.mvp.domain.model.Goal
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.Habit
import com.timewallet.mvp.domain.model.HabitLog
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TaskPriority
import com.timewallet.mvp.domain.model.TaskStatus
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class DayPlanItemSource {
    TASK,
    HABIT,
    GOAL_DEFICIT;

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String = when (this) {
        TASK -> locale.tr("Việc cần làm", "Task")
        HABIT -> locale.tr("Thói quen", "Habit")
        GOAL_DEFICIT -> locale.tr("Bù mục tiêu", "Goal catch-up")
    }
}

data class DayPlanItem(
    val id: String,
    val title: String,
    val category: TimeCategory,
    val dateLocal: String,
    val startMinute: Int,
    val endMinute: Int,
    val source: DayPlanItemSource,
    val reason: String,
    val priorityScore: Int,
    val tagId: String? = null,
    val taskId: String? = null,
    val habitId: String? = null,
    val goalId: String? = null,
    val selected: Boolean = true,
    val conflictMessage: String? = null
) {
    val durationMinutes: Int get() = (endMinute - startMinute).coerceAtLeast(5)
    val startHm: String get() = formatMinuteHm(startMinute)
    val endHm: String get() = formatMinuteHm(endMinute)
    val hasConflict: Boolean get() = !conflictMessage.isNullOrBlank()
}

data class DayPlanProposal(
    val targetDateLocal: String,
    val items: List<DayPlanItem>,
    val totalPlannedMinutes: Int,
    val totalFreeGapMinutes: Int,
    val summaryLine: String,
    val skippedReasons: List<String> = emptyList(),
    val protectHabitualBreaks: Boolean = true,
    val inferredRestSummary: String? = null
) {
    val selectedItems: List<DayPlanItem> get() = items.filter { it.selected }
    val selectedCount: Int get() = selectedItems.size
    val selectedMinutes: Int get() = selectedItems.sumOf { it.durationMinutes }
    val conflictCount: Int get() = selectedItems.count { it.hasConflict }
    val hasConflicts: Boolean get() = conflictCount > 0
}

private fun formatMinuteHm(minute: Int): String {
    val clamped = minute.coerceIn(0, 23 * 60 + 59)
    return "%02d:%02d".format(clamped / 60, clamped % 60)
}

/**
 * Cửa sổ sinh hoạt/ngủ nghỉ suy luận trực tiếp từ dữ liệu lịch sử thực tế của người dùng,
 * KHÔNG áp đặt cố định giờ ăn/ngủ mặc định cho mọi người dùng.
 */
data class UserScheduleAvailabilityProfile(
    val earliestWakeMin: Int,
    val latestActiveEndMin: Int,
    val habitualBreakWindows: List<Pair<Int, Int>>,
    val inferredFromUserLogs: Boolean
) {
    fun overlapsHabitualBreak(startMin: Int, endMin: Int): Boolean =
        habitualBreakWindows.any { (bs, be) -> startMin < be && bs < endMin }

    fun describe(locale: AppLocale): String? {
        if (!inferredFromUserLogs || habitualBreakWindows.isEmpty()) return null
        val spans = habitualBreakWindows.take(2).joinToString(", ") { (s, e) ->
            "${formatMinuteHm(s)}–${formatMinuteHm(e)}"
        }
        return locale.tr(
            "Chừa giờ nghỉ theo thói quen đã ghi ($spans).",
            "Keeping habitual rest windows open ($spans)."
        )
    }

    companion object {
        private const val FALLBACK_DAY_START = 7 * 60     // 07:00 nếu chưa có dữ liệu ngủ/sinh hoạt
        private const val FALLBACK_DAY_END = 23 * 60      // 23:00 linh hoạt hơn, không khóa 22:30 cứng

        fun fromHistory(
            records: List<LedgerRecord>,
            referenceDate: LocalDate,
            zone: ZoneId
        ): UserScheduleAvailabilityProfile {
            val fromDate = referenceDate.minusDays(14)
            val fromMs = fromDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val toMs = referenceDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

            val validHistory = records.filter { r ->
                !r.isCancelled &&
                    !r.isNeedsReconciliation &&
                    r.layer != TimeLayer.PLANNED &&
                    !r.status.equals("PLANNED", ignoreCase = true) &&
                    r.startedAt != null && r.endedAt != null &&
                    r.endedAt > fromMs && r.startedAt < toMs
            }

            // 1. Suy luận giờ thức & giờ kết thúc ngày từ các phiên SLEEP và hoạt động thực tế.
            val wakeMins = mutableListOf<Int>()
            val earliestActivityMins = mutableListOf<Int>()
            val latestActivityMins = mutableListOf<Int>()
            val breakCandidates = mutableListOf<Pair<Int, Int>>()

            for (r in validHistory) {
                val sZdt = Instant.ofEpochMilli(r.startedAt!!).atZone(zone)
                val eZdt = Instant.ofEpochMilli(r.endedAt!!).atZone(zone)
                val sMin = sZdt.hour * 60 + sZdt.minute
                val eMin = eZdt.hour * 60 + eZdt.minute

                if (r.category == TimeCategory.SLEEP) {
                    if (eMin in (4 * 60)..(12 * 60)) wakeMins += eMin
                    if (sMin in (20 * 60)..(23 * 60 + 59)) latestActivityMins += sMin
                } else {
                    if (sMin in (4 * 60)..(23 * 60)) earliestActivityMins += sMin
                    if (eMin in (12 * 60)..(23 * 60 + 45)) latestActivityMins += eMin
                    if (r.category in setOf(TimeCategory.REST, TimeCategory.LIFE) &&
                        r.durationSeconds in (15 * 60L)..(90 * 60L) &&
                        sZdt.toLocalDate() == eZdt.toLocalDate() &&
                        eMin > sMin
                    ) {
                        // Gom vào khung nửa giờ gần nhất để tìm bữa ăn / giờ nghỉ lặp lại thực sự của người dùng
                        val snappedS = (sMin / 30) * 30
                        val snappedE = ((eMin + 29) / 30) * 30
                        if (snappedE - snappedS in 30..90) {
                            breakCandidates += snappedS to snappedE
                        }
                    }
                }
            }

            // Chỉ coi là thói quen lặp lại khi có >= 2 lần trong lịch sử (tránh áp đặt giờ ăn cố định).
            val repeatedBreaks = breakCandidates
                .groupingBy { it }
                .eachCount()
                .filterValues { it >= 2 }
                .keys
                .sortedBy { it.first }
                .take(3)

            val inferredStart = when {
                wakeMins.isNotEmpty() -> wakeMins.sorted()[wakeMins.size / 2]
                earliestActivityMins.isNotEmpty() -> earliestActivityMins.min().coerceIn(5 * 60, 9 * 60)
                else -> FALLBACK_DAY_START
            }
            val inferredEnd = when {
                latestActivityMins.isNotEmpty() -> maxOf(FALLBACK_DAY_END, latestActivityMins.max()).coerceAtMost(23 * 60 + 45)
                else -> FALLBACK_DAY_END
            }.coerceAtLeast(inferredStart + 120)

            return UserScheduleAvailabilityProfile(
                earliestWakeMin = inferredStart,
                latestActiveEndMin = inferredEnd,
                habitualBreakWindows = repeatedBreaks,
                inferredFromUserLogs = wakeMins.isNotEmpty() || repeatedBreaks.isNotEmpty()
            )
        }
    }
}

/**
 * Bộ lập kế hoạch cả ngày chạy thuần Kotlin ở tầng Domain (không cần LLM).
 *
 * Đặc điểm:
 * - Giữ nguyên thời lượng yêu cầu chính xác (không cắt tròn 20p xuống 15p).
 * - Tôn trọng lịch sử sinh hoạt riêng của từng người dùng thay vì áp đặt giờ ăn/ngủ cố định.
 * - Phát hiện trùng lịch ngay lập tức khi điều chỉnh (cả với lịch sẵn có và giữa các mục vừa chọn).
 */
object DailySchedulePlannerEngine {

    private const val BUFFER_MINUTES = 10
    private const val MIN_REMAINING_GAP_TODAY = 60

    private data class MutableWindow(var start: Int, val end: Int) {
        val length: Int get() = end - start
    }

    private data class CandidateWork(
        val title: String,
        val category: TimeCategory,
        val durationMinutes: Int,
        val source: DayPlanItemSource,
        val reason: String,
        val priorityScore: Int,
        val preferredStartMin: Int? = null,
        val tagId: String? = null,
        val taskId: String? = null,
        val habitId: String? = null,
        val goalId: String? = null
    )

    fun recommendedTargetDate(
        nowEpochMs: Long,
        records: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        zone: ZoneId = ZoneId.systemDefault()
    ): LocalDate {
        val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zone)
        val today = nowZdt.toLocalDate()
        val nowMin = nowZdt.hour * 60 + nowZdt.minute
        val profile = UserScheduleAvailabilityProfile.fromHistory(records, today, zone)
        if (nowMin >= (profile.latestActiveEndMin - 60) || (!profile.inferredFromUserLogs && nowMin >= 19 * 60)) {
            return today.plusDays(1)
        }
        val windows = computeUsableWindows(
            targetDate = today,
            today = today,
            nowMin = nowMin,
            records = records,
            activeTimer = activeTimer,
            profile = profile,
            protectHabitualBreaks = true,
            nowEpochMs = nowEpochMs,
            zone = zone
        )
        val remainingGap = windows.sumOf { it.length }
        return if (remainingGap < MIN_REMAINING_GAP_TODAY) today.plusDays(1) else today
    }

    fun generateDayPlan(
        targetDate: LocalDate,
        records: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        tasks: List<TaskItem> = emptyList(),
        habits: List<Habit> = emptyList(),
        habitLogs: List<HabitLog> = emptyList(),
        goals: List<Goal> = emptyList(),
        budgets: List<CategoryTimeBudget> = emptyList(),
        tags: List<Tag> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: AppLocale = AppLocale.VI,
        protectHabitualBreaks: Boolean = true
    ): DayPlanProposal {
        val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zone)
        val today = nowZdt.toLocalDate()
        val nowMin = nowZdt.hour * 60 + nowZdt.minute
        val targetDateLocal = targetDate.toString()
        val profile = UserScheduleAvailabilityProfile.fromHistory(records, today, zone)

        val windows = computeUsableWindows(
            targetDate = targetDate,
            today = today,
            nowMin = nowMin,
            records = records,
            activeTimer = activeTimer,
            profile = profile,
            protectHabitualBreaks = protectHabitualBreaks,
            nowEpochMs = nowEpochMs,
            zone = zone
        ).toMutableList()

        val totalFreeGap = windows.sumOf { it.length }
        if (totalFreeGap < 5) {
            return DayPlanProposal(
                targetDateLocal = targetDateLocal,
                items = emptyList(),
                totalPlannedMinutes = 0,
                totalFreeGapMinutes = totalFreeGap,
                summaryLine = locale.tr(
                    "Không còn đủ khoảng trống trong lịch trình ngày $targetDateLocal.",
                    "Not enough open schedule slots remaining for $targetDateLocal."
                ),
                skippedReasons = listOf(
                    locale.tr("Ngày $targetDateLocal đã kín lịch hoặc không còn khoảng trống phù hợp.", "Schedule for $targetDateLocal has no usable gaps left.")
                ),
                protectHabitualBreaks = protectHabitualBreaks,
                inferredRestSummary = profile.describe(locale)
            )
        }

        val dayRecords = records.filter { it.date == targetDateLocal }
        val alreadyPlannedTaskIds = dayRecords
            .filter { it.layer == TimeLayer.PLANNED && !it.taskId.isNullOrBlank() }
            .mapNotNull { it.taskId }
            .toSet()
        val alreadyPlannedHabitIds = dayRecords
            .filter { it.layer == TimeLayer.PLANNED && !it.habitId.isNullOrBlank() }
            .mapNotNull { it.habitId }
            .toSet()
        val completedHabitIds = habitLogs
            .filter { it.dateLocal == targetDateLocal && it.completed }
            .map { it.habitId }
            .toSet()

        val blockedCategories = computeBlockedMaxCategories(
            targetDate = targetDate,
            records = records,
            goals = goals,
            budgets = budgets,
            nowEpochMs = nowEpochMs,
            zone = zone
        )

        val candidates = mutableListOf<CandidateWork>()
        val skippedReasons = mutableListOf<String>()

        // 1. Việc cần làm (Tasks) — giữ nguyên thời lượng ước tính chính xác (>= 5p).
        tasks.asSequence()
            .filter { it.status != TaskStatus.DONE && it.status != TaskStatus.ARCHIVED }
            .filter { it.id !in alreadyPlannedTaskIds }
            .forEach { task ->
                val dueDate = task.dueDateLocal?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val isDueOrOverdue = dueDate != null && !dueDate.isAfter(targetDate)
                val baseScore = when {
                    dueDate != null && dueDate.isBefore(targetDate) -> 1200
                    dueDate == targetDate -> 1000
                    else -> 200
                } + when (task.priority) {
                    TaskPriority.P1 -> 300
                    TaskPriority.P2 -> 150
                    TaskPriority.P3 -> 50
                }
                val duration = (task.estimatedMinutes ?: 45).coerceIn(5, 240)
                val prefMin = if (dueDate == targetDate) parseHmMinutes(task.dueTimeLocal) else null
                val reason = when {
                    dueDate != null && dueDate.isBefore(targetDate) -> locale.tr("Quá hạn (${task.priority.badgeText})", "Overdue (${task.priority.badgeText})")
                    dueDate == targetDate -> locale.tr("Đến hạn (${task.priority.badgeText})", "Due (${task.priority.badgeText})")
                    else -> locale.tr("Ưu tiên ${task.priority.badgeText}", "Priority ${task.priority.badgeText}")
                }
                if (task.category in blockedCategories && !isDueOrOverdue) {
                    skippedReasons += locale.tr(
                        "Bỏ qua '${task.title}' vì ${task.category.localizedName(locale)} đã chạm giới hạn.",
                        "Skipped '${task.title}' because ${task.category.localizedName(locale)} reached its cap."
                    )
                } else {
                    candidates += CandidateWork(
                        title = task.title,
                        category = task.category,
                        durationMinutes = duration,
                        source = DayPlanItemSource.TASK,
                        reason = reason,
                        priorityScore = baseScore,
                        preferredStartMin = prefMin,
                        tagId = task.tagId,
                        taskId = task.id,
                        goalId = task.goalId
                    )
                }
            }

        // 2. Thói quen (Habits) — bảo toàn chính xác `minSessionMinutes` (vd: 20p giữ đúng 20p!).
        val isoBit = 1 shl (targetDate.dayOfWeek.value - 1)
        habits.asSequence()
            .filter { !it.isArchived }
            .filter { it.id !in alreadyPlannedHabitIds && it.id !in completedHabitIds }
            .filter { (it.daysMask and isoBit) != 0 || it.daysMask == 0 }
            .forEach { habit ->
                if (habit.category in blockedCategories) {
                    skippedReasons += locale.tr(
                        "Bỏ qua thói quen '${habit.title}' vì ${habit.category.localizedName(locale)} đã chạm giới hạn.",
                        "Skipped habit '${habit.title}' because ${habit.category.localizedName(locale)} reached its cap."
                    )
                } else {
                    val exactDur = habit.minSessionMinutes.coerceIn(5, 180)
                    val durText = AppTimeFormat.compactMinutes(exactDur, locale)
                    candidates += CandidateWork(
                        title = habit.title,
                        category = habit.category,
                        durationMinutes = exactDur,
                        source = DayPlanItemSource.HABIT,
                        reason = locale.tr("Thói quen ($durText)", "Daily habit ($durText)"),
                        priorityScore = 420,
                        tagId = habit.tagId,
                        habitId = habit.id,
                        goalId = habit.goalId
                    )
                }
            }

        // 3. Bù mục tiêu tối thiểu còn thiếu (GoalKind.MIN)
        val tagsById = tags.associateBy { it.id }
        val goalSummaries = GoalRules.summaries(
            goals = goals,
            records = records,
            tagNameOf = { tid -> tagsById[tid]?.name },
            today = targetDate,
            nowEpochMs = nowEpochMs,
            zone = zone,
            activeTimer = activeTimer
        )
        val plannedRecordsOnTarget = dayRecords.filter { it.layer == TimeLayer.PLANNED }
        goalSummaries
            .filter { it.latest.kind == GoalKind.MIN }
            .forEach { summary ->
                val goal = summary.latest
                val progress = summary.progress ?: return@forEach
                val rawRemainingSeconds = (goal.targetSeconds - progress.usedSeconds).coerceAtLeast(0L)
                if (rawRemainingSeconds <= 0L) return@forEach

                val tag = if (goal.targetType == GoalTargetType.TAG) tagsById[goal.targetKey] else null
                val category = if (goal.targetType == GoalTargetType.TAG) {
                    tag?.category ?: TimeCategory.WORK
                } else {
                    TimeCategory.fromKeyOrDefault(goal.targetKey)
                }
                if (category in blockedCategories) return@forEach

                val targetTagId = if (goal.targetType == GoalTargetType.TAG) goal.targetKey else null
                val alreadyPlannedGoalSeconds = plannedRecordsOnTarget
                    .filter { rec ->
                        if (targetTagId != null) rec.tagId == targetTagId else rec.category == category
                    }
                    .sumOf { it.durationSeconds }
                val remainingAfterPlannedMin = ((rawRemainingSeconds - alreadyPlannedGoalSeconds).coerceAtLeast(0L) / 60L).toInt()
                if (remainingAfterPlannedMin < 5) return@forEach

                val title = if (tag != null) {
                    locale.tr("Tập trung ${tag.name}", "Focus: ${tag.name}")
                } else {
                    locale.tr("Bù mục tiêu ${category.localizedName(locale)}", "${category.localizedName(locale)} goal catch-up")
                }
                val sessionMin = remainingAfterPlannedMin.coerceIn(5, 60)
                val periodLabel = if (goal.period == GoalPeriod.DAY) locale.tr("ngày", "day") else locale.tr("tuần", "week")
                val remLabel = AppTimeFormat.compactMinutes(remainingAfterPlannedMin, locale)
                candidates += CandidateWork(
                    title = title,
                    category = category,
                    durationMinutes = sessionMin,
                    source = DayPlanItemSource.GOAL_DEFICIT,
                    reason = locale.tr("Còn thiếu $remLabel ($periodLabel)", "$remLabel left ($periodLabel)"),
                    priorityScore = 360,
                    tagId = targetTagId,
                    goalId = goal.id
                )
            }

        val sortedCandidates = candidates.sortedWith(
            compareByDescending<CandidateWork> { it.priorityScore }
                .thenBy { it.preferredStartMin ?: Int.MAX_VALUE }
        )

        val placed = mutableListOf<DayPlanItem>()
        for (candidate in sortedCandidates) {
            val slot = allocateSlot(windows, candidate.durationMinutes, candidate.preferredStartMin)
            if (slot == null) {
                val durText = AppTimeFormat.compactMinutes(candidate.durationMinutes, locale)
                skippedReasons += locale.tr(
                    "Chưa đủ khoảng trống liên tục $durText cho '${candidate.title}'.",
                    "Not enough continuous $durText gap for '${candidate.title}'."
                )
                continue
            }
            placed += DayPlanItem(
                id = UUID.randomUUID().toString(),
                title = candidate.title,
                category = candidate.category,
                dateLocal = targetDateLocal,
                startMinute = slot.first,
                endMinute = slot.second,
                source = candidate.source,
                reason = candidate.reason,
                priorityScore = candidate.priorityScore,
                tagId = candidate.tagId,
                taskId = candidate.taskId,
                habitId = candidate.habitId,
                goalId = candidate.goalId,
                selected = true
            )
            if (placed.size >= 10) break
        }

        val rawProposal = DayPlanProposal(
            targetDateLocal = targetDateLocal,
            items = placed.sortedBy { it.startMinute },
            totalPlannedMinutes = placed.sumOf { it.durationMinutes },
            totalFreeGapMinutes = totalFreeGap,
            summaryLine = "",
            skippedReasons = skippedReasons.distinct().take(4),
            protectHabitualBreaks = protectHabitualBreaks,
            inferredRestSummary = if (protectHabitualBreaks) profile.describe(locale) else null
        )
        return refreshProposalState(
            proposal = rawProposal,
            records = records,
            activeTimer = activeTimer,
            zone = zone,
            locale = locale,
            nowEpochMs = nowEpochMs
        )
    }

    /**
     * Đồng bộ hóa trạng thái xung đột thời gian & tóm tắt mỗi khi người dùng bật/tắt hoặc sửa giờ/thời lượng.
     */
    fun refreshProposalState(
        proposal: DayPlanProposal,
        records: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: AppLocale = AppLocale.VI,
        nowEpochMs: Long = System.currentTimeMillis()
    ): DayPlanProposal {
        val targetDate = runCatching { LocalDate.parse(proposal.targetDateLocal) }.getOrNull()
        val existingDayBlocks = if (targetDate != null) {
            ScheduleGridEngine.buildDayScheduleModel(
                date = targetDate,
                records = records,
                activeTimer = activeTimer,
                nowEpochMs = nowEpochMs,
                zone = zone
            ).timedBlocks
        } else emptyList()

        val selectedItems = proposal.items.filter { it.selected }
        val updatedItems = proposal.items.map { item ->
            if (!item.selected) {
                item.copy(conflictMessage = null)
            } else {
                val reasons = mutableListOf<String>()
                val existingConflict = existingDayBlocks.firstOrNull { blk ->
                    blk.startMinute < item.endMinute && blk.endMinute > item.startMinute
                }
                if (existingConflict != null) {
                    reasons += locale.tr(
                        "Trùng với '${existingConflict.title}' (${ScheduleGridEngine.formatHmWindow(existingConflict.startMinute, existingConflict.endMinute)})",
                        "Overlaps '${existingConflict.title}' (${ScheduleGridEngine.formatHmWindow(existingConflict.startMinute, existingConflict.endMinute)})"
                    )
                }
                val peerConflict = selectedItems.firstOrNull { other ->
                    other.id != item.id &&
                        other.dateLocal == item.dateLocal &&
                        other.startMinute < item.endMinute &&
                        other.endMinute > item.startMinute
                }
                if (peerConflict != null) {
                    reasons += locale.tr(
                        "Trùng với '${peerConflict.title}' (${peerConflict.startHm}–${peerConflict.endHm})",
                        "Overlaps '${peerConflict.title}' (${peerConflict.startHm}–${peerConflict.endHm})"
                    )
                }
                item.copy(conflictMessage = reasons.firstOrNull())
            }
        }

        val activeCount = updatedItems.count { it.selected }
        val activeMinutes = updatedItems.filter { it.selected }.sumOf { it.durationMinutes }
        val conflictCount = updatedItems.count { it.selected && it.hasConflict }
        val activeDurText = AppTimeFormat.compactMinutes(activeMinutes, locale)
        val gapDurText = AppTimeFormat.compactMinutes(proposal.totalFreeGapMinutes, locale)

        val summary = when {
            updatedItems.isEmpty() -> locale.tr(
                "Chưa có việc cần làm, thói quen hay mục tiêu thiếu nào cần xếp thêm.",
                "No pending tasks, habits, or unmet goals to schedule right now."
            )
            conflictCount > 0 -> locale.tr(
                "Đã chọn $activeCount khung ($activeDurText) · Phát hiện $conflictCount khung bị trùng giờ, hãy chỉnh lại trước khi xác nhận.",
                "Selected $activeCount slots ($activeDurText) · $conflictCount overlap conflict(s) found — adjust before confirming."
            )
            activeCount == 0 -> locale.tr(
                "Đang bỏ chọn toàn bộ · Còn $gapDurText trống trong ngày.",
                "No slots selected · $gapDurText open gap available."
            )
            else -> locale.tr(
                "Sẵn sàng xếp $activeCount khung ($activeDurText) trong $gapDurText trống · Không phát hiện trùng lịch.",
                "Ready to schedule $activeCount slots ($activeDurText) within $gapDurText open time · No conflicts."
            )
        }

        return proposal.copy(
            items = updatedItems,
            totalPlannedMinutes = activeMinutes,
            summaryLine = summary
        )
    }

    private fun computeUsableWindows(
        targetDate: LocalDate,
        today: LocalDate,
        nowMin: Int,
        records: List<LedgerRecord>,
        activeTimer: ActiveTimerSession?,
        profile: UserScheduleAvailabilityProfile,
        protectHabitualBreaks: Boolean,
        nowEpochMs: Long,
        zone: ZoneId
    ): List<MutableWindow> {
        val dayModel = ScheduleGridEngine.buildDayScheduleModel(
            date = targetDate,
            records = records,
            activeTimer = activeTimer,
            nowEpochMs = nowEpochMs,
            zone = zone
        )
        val earliestStart = if (targetDate == today) {
            maxOf(profile.earliestWakeMin, ceilTo5(nowMin + 5))
        } else {
            profile.earliestWakeMin
        }
        val windows = mutableListOf<MutableWindow>()
        for (gap in dayModel.freeGaps) {
            val clippedStart = ceilTo5(maxOf(gap.startMinute, earliestStart))
            val clippedEnd = minOf(gap.endMinute, profile.latestActiveEndMin)
            if (clippedEnd - clippedStart < 5) continue

            var segments = listOf(clippedStart to clippedEnd)
            if (protectHabitualBreaks) {
                for ((bStart, bEnd) in profile.habitualBreakWindows) {
                    segments = segments.flatMap { (s, e) -> splitAroundWindow(s, e, bStart, bEnd) }
                }
            }
            segments.forEach { (s, e) ->
                if (e - s >= 5) windows += MutableWindow(s, e)
            }
        }
        return windows
    }

    private fun splitAroundWindow(
        start: Int,
        end: Int,
        blockStart: Int,
        blockEnd: Int
    ): List<Pair<Int, Int>> {
        if (end <= blockStart || start >= blockEnd) return listOf(start to end)
        val result = mutableListOf<Pair<Int, Int>>()
        if (start < blockStart) result += start to blockStart
        if (end > blockEnd) result += blockEnd to end
        return result
    }

    private fun allocateSlot(
        windows: MutableList<MutableWindow>,
        durationMinutes: Int,
        preferredStartMin: Int?
    ): Pair<Int, Int>? {
        val orderedIndices = if (preferredStartMin != null) {
            windows.indices.sortedBy { idx ->
                kotlin.math.abs(windows[idx].start - preferredStartMin)
            }
        } else {
            windows.indices.toList()
        }

        for (idx in orderedIndices) {
            val win = windows[idx]
            if (win.length < durationMinutes) continue
            val chosenStart = if (preferredStartMin != null &&
                preferredStartMin >= win.start &&
                preferredStartMin + durationMinutes <= win.end
            ) {
                ceilTo5(preferredStartMin)
            } else {
                // Căn mốc bắt đầu sạch theo bội 5 phút nhưng GIỮ NGUYÊN chính xác durationMinutes (vd: 07:45–08:05 = 20p).
                ceilTo5(win.start)
            }
            val chosenEnd = chosenStart + durationMinutes
            if (chosenEnd > win.end) continue

            val beforeLen = chosenStart - win.start
            val afterStart = ceilTo5(chosenEnd + BUFFER_MINUTES)
            val afterLen = win.end - afterStart
            windows.removeAt(idx)
            var insertAt = idx
            if (beforeLen >= 10) {
                windows.add(insertAt++, MutableWindow(win.start, chosenStart - BUFFER_MINUTES))
            }
            if (afterLen >= 5) {
                windows.add(insertAt, MutableWindow(afterStart, win.end))
            }
            windows.sortBy { it.start }
            return chosenStart to chosenEnd
        }
        return null
    }

    private fun computeBlockedMaxCategories(
        targetDate: LocalDate,
        records: List<LedgerRecord>,
        goals: List<Goal>,
        budgets: List<CategoryTimeBudget>,
        nowEpochMs: Long,
        zone: ZoneId
    ): Set<TimeCategory> {
        val blocked = mutableSetOf<TimeCategory>()
        val targetDateLocal = targetDate.toString()
        val dayRecords = records.filter { it.date == targetDateLocal }
        budgets.filter { it.period == BudgetPeriod.DAILY }.forEach { budget ->
            val usedSec = dayRecords
                .filter { it.category == budget.category }
                .sumOf { it.durationSeconds }
            if (usedSec >= budget.targetSeconds) {
                blocked += budget.category
            }
        }
        goals.filter { it.kind == GoalKind.MAX && it.targetType == GoalTargetType.CATEGORY }.forEach { goal ->
            val cat = TimeCategory.fromKeyOrNull(goal.targetKey) ?: return@forEach
            val usedSec = GoalRules.progress(goal, records, targetDate, nowEpochMs, zone).usedSeconds
            if (usedSec >= goal.targetSeconds) {
                blocked += cat
            }
        }
        return blocked
    }

    private fun parseHmMinutes(hm: String?): Int? {
        val raw = hm?.trim().orEmpty()
        val parts = raw.split(':')
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun ceilTo5(minute: Int): Int {
        val rem = minute % 5
        return if (rem == 0) minute else minute + (5 - rem)
    }
}
