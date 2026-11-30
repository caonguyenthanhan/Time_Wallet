package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.ActiveTimerSession
import com.timewallet.mvp.domain.model.CategoryTimeBudget
import com.timewallet.mvp.domain.model.ConfirmationState
import com.timewallet.mvp.domain.model.Goal
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.model.TagAssignmentUndoToken
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Tổng hợp số liệu của một kỳ, cộng từ LedgerAnalyticsCalculator.computeDayStats theo từng ngày. */
data class PeriodFigures(
    val period: QueryPeriod,
    val timedSeconds: Long,
    val untimedSeconds: Long,
    val plannedSeconds: Long,
    val timedByCategory: Map<TimeCategory, Long>,
    val untimedByCategory: Map<TimeCategory, Long>,
    val plannedByCategory: Map<TimeCategory, Long>
) {
    val hasAnyData: Boolean get() = timedSeconds > 0L || untimedSeconds > 0L || plannedSeconds > 0L
}

data class QueryAnswer(
    val headline: String,
    val lines: List<String>,
    val figures: PeriodFigures,
    val compareFigures: PeriodFigures? = null,
    val notes: List<String> = emptyList()
)

/**
 * AI-01 Slice B — thực thi câu hỏi chỉ-đọc trên danh sách bản ghi đã nằm trong RAM.
 * Không ghi DB, không gọi mạng. Mọi con số đến từ LedgerAnalyticsCalculator.computeDayStats
 * (đã tách timed / untimed / planned và khử trùng khoảng giờ), engine này chỉ cộng theo khoảng ngày.
 */
object LedgerQueryEngine {

    fun execute(
        intent: QueryIntent,
        records: List<LedgerRecord>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        activeTimer: ActiveTimerSession? = null,
        budgets: List<CategoryTimeBudget> = emptyList(),
        tags: List<Tag> = emptyList(),
        goals: List<Goal> = emptyList(),
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val primary = aggregate(intent.period, records, zoneId, nowEpochMs, activeTimer)
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val resolvedTag = resolveTargetTag(intent, tags)

        // R02: câu hỏi ngân sách / mục tiêu đi theo đường riêng (một vòng, dùng chung dữ liệu với Tổng quan/Thống kê).
        if (intent.metric == QueryMetric.BUDGET) {
            return budgetAnswer(intent, primary, budgets, goals, tags, resolvedTag, records, zoneId, nowEpochMs, activeTimer, today, locale)
        }
        val compare = intent.compareTo?.let { aggregate(it, records, zoneId, nowEpochMs, activeTimer) }

        val notes = mutableListOf<String>()
        if (intent.period.end.isAfter(today) || intent.compareTo?.end?.isAfter(today) == true) {
            notes.add(
                if (en) "Counts only elapsed activity up to now; upcoming time counts as planned."
                else "Chỉ tính phần đã diễn ra tới hiện tại; ngày chưa tới được tính là dự kiến."
            )
        }
        if (primary.untimedSeconds > 0L && intent.metric != QueryMetric.UNTIMED) {
            val totalFmt = fmt(primary.timedSeconds + primary.untimedSeconds, locale)
            val timedFmt = fmt(primary.timedSeconds, locale)
            val untimedFmt = fmt(primary.untimedSeconds, locale)
            notes.add(
                if (en) "Recorded $totalFmt total ($timedFmt timed and $untimedFmt unplaced, tracked separately)."
                else "Đã ghi nhận $totalFmt gồm $timedFmt có mốc giờ và $untimedFmt chưa gắn giờ (tách riêng)."
            )
        }

        if (intent.metric == QueryMetric.TYPICAL_WINDOW) {
            return typicalWindowAnswer(intent, primary, records, resolvedTag, zoneId, nowEpochMs, notes, locale)
        }

        if (resolvedTag != null || !intent.tagName.isNullOrBlank()) {
            return tagAnswer(intent, primary, compare, records, resolvedTag, tags, zoneId, nowEpochMs, activeTimer, notes, locale)
        }

        if (compare != null) return buildComparison(intent, primary, compare, notes, locale)

        if (!primary.hasAnyData) {
            val periodTxt = intent.period.localizedLabel(locale)
            return QueryAnswer(
                headline = if (en) "No data recorded for $periodTxt." else "Chưa có dữ liệu trong $periodTxt.",
                lines = listOf(if (en) "Record an activity and ask again." else "Hãy ghi nhận hoạt động rồi hỏi lại."),
                figures = primary,
                notes = notes
            )
        }

        val cat = intent.category
        return when (intent.metric) {
            QueryMetric.TOTAL -> if (cat == null) totalAnswer(intent, primary, notes, locale) else categoryAnswer(intent, primary, cat, records, tags, zoneId, nowEpochMs, activeTimer, notes, locale)
            QueryMetric.UNTIMED -> untimedAnswer(intent, primary, notes, locale)
            QueryMetric.PLANNED -> plannedAnswer(intent, primary, notes, locale)
            QueryMetric.TOP_CATEGORY -> rankAnswer(intent, primary, top = true, notes = notes, locale = locale)
            QueryMetric.LEAST_CATEGORY -> rankAnswer(intent, primary, top = false, notes = notes, locale = locale)
            QueryMetric.BREAKDOWN -> breakdownAnswer(intent, primary, notes, locale)
            QueryMetric.BUDGET -> error("BUDGET được xử lý ở trên")
            QueryMetric.TYPICAL_WINDOW -> error("TYPICAL_WINDOW được xử lý ở trên")
        }
    }

    // ------------------------------------------------------------------ ngân sách (R02)

    private fun budgetAnswer(
        intent: QueryIntent,
        primary: PeriodFigures,
        budgets: List<CategoryTimeBudget>,
        goals: List<Goal>,
        tags: List<Tag>,
        resolvedTag: Tag?,
        records: List<LedgerRecord>,
        zoneId: ZoneId,
        nowEpochMs: Long,
        activeTimer: ActiveTimerSession?,
        today: java.time.LocalDate,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val notes = mutableListOf<String>()
        if (intent.compareTo != null) {
            notes.add(
                if (en) "Budgets show current period status only without multi-period comparison."
                else "Ngân sách không có so sánh hai kỳ; chỉ hiển thị mức hiện tại."
            )
        }

        val activeTags = tags.filter { !it.isArchived }
        val tagMap = activeTags.associateBy { it.id }
        val activeGoals = GoalRules.summaries(
            goals = goals,
            records = records,
            tagNameOf = { id -> tagMap[id]?.name },
            today = today,
            nowEpochMs = nowEpochMs,
            zone = zoneId,
            activeTimer = activeTimer
        ).filter { it.progress != null }

        if (budgets.isEmpty() && activeGoals.isEmpty()) {
            return QueryAnswer(
                headline = if (en) "You haven't set any budgets yet." else "Bạn chưa đặt ngân sách nào.",
                lines = listOf(
                    if (en) "Set a category or tag goal/budget in Insights, then ask again."
                    else "Hãy đặt mục tiêu hoặc ngân sách theo danh mục/Tag ở tab Thống kê rồi hỏi lại."
                ),
                figures = primary,
                notes = notes
            )
        }

        // Bảo toàn nguyên vẹn hành vi cũ khi chỉ có CategoryTimeBudget (R02 & V106BudgetQueryTest)
        if (activeGoals.isEmpty()) {
            val all = LedgerAnalyticsCalculator.computeBudgetProgress(budgets, records, zoneId, nowEpochMs, activeTimer)
            val cat = intent.category
            val shown = if (cat == null) all else all.filter { it.category == cat }
            if (shown.isEmpty()) {
                val catName = cat?.localizedName(locale) ?: if (en) "this category" else "danh mục này"
                return QueryAnswer(
                    headline = if (en) "No budget set for $catName." else "Bạn chưa đặt ngân sách cho $catName.",
                    lines = all.take(MAX_BUDGET_LINES).map { budgetLine(it, locale) },
                    figures = primary,
                    notes = notes
                )
            }
            if (intent.period.start.isAfter(today) || intent.period.end.isBefore(today)) {
                notes.add(
                    if (en) "Budgets are always calculated for the current day/week regardless of the requested range."
                    else "Ngân sách luôn tính cho ngày/tuần hiện tại, không theo khoảng ngày bạn hỏi."
                )
            }
            notes.add(
                if (en) "Recorded totals include unplaced durations; planned activities are excluded."
                else "Đã ghi nhận gồm cả thời lượng chưa gắn giờ; hoạt động dự kiến không được tính."
            )
            val exceeded = shown.count { it.combinedIsExceeded }
            val headline = if (shown.size == 1) {
                val p = shown[0]
                if (en) {
                    "Budget ${p.category.localizedName(locale)} (${p.targetFormatted(locale)}): recorded ${p.combinedUsedFormatted(locale)}, ${p.combinedDifferenceLabel(locale).lowercase(Locale.ROOT)}."
                } else {
                    "Ngân sách ${p.category.displayName} (${p.targetFormatted(locale)}): đã ghi nhận ${p.combinedUsedFormatted(locale)}, ${p.combinedDifferenceLabel(locale).lowercase()}."
                }
            } else {
                if (en) {
                    "Current budgets: ${shown.size} categories" + if (exceeded > 0) ", $exceeded exceeded." else ", none exceeded."
                } else {
                    "Ngân sách hiện tại: ${shown.size} danh mục" + if (exceeded > 0) ", $exceeded đã vượt mục tiêu." else ", chưa danh mục nào vượt mục tiêu."
                }
            }
            return QueryAnswer(
                headline = headline,
                lines = if (shown.size == 1) listOf(budgetLine(shown[0], locale)) else shown.take(MAX_BUDGET_LINES).map { budgetLine(it, locale) },
                figures = primary,
                notes = notes
            )
        }

        // Thống nhất cả Goal mới và CategoryTimeBudget cũ chưa trùng trên cùng một phép tính với Thống kê/Mục tiêu.
        val allBudgets = LedgerAnalyticsCalculator.computeBudgetProgress(budgets, records, zoneId, nowEpochMs, activeTimer)
        val coveredWeeklyMaxCategories = activeGoals
            .filter {
                it.latest.targetType == GoalTargetType.CATEGORY &&
                    it.latest.kind == GoalKind.MAX &&
                    it.latest.period == GoalPeriod.WEEK
            }
            .mapTo(HashSet()) { it.latest.targetKey }
        val uncoveredBudgets = allBudgets.filter {
            it.period != com.timewallet.mvp.domain.model.BudgetPeriod.WEEKLY || it.category.key !in coveredWeeklyMaxCategories
        }

        val cat = intent.category
        val matchedGoals = activeGoals.filter { s ->
            when {
                resolvedTag != null -> s.latest.targetType == GoalTargetType.TAG && s.latest.targetKey == resolvedTag.id
                cat != null -> (s.latest.targetType == GoalTargetType.CATEGORY && s.latest.targetKey == cat.key) ||
                    (s.latest.targetType == GoalTargetType.TAG && tagMap[s.latest.targetKey]?.category == cat)
                else -> true
            }
        }
        val matchedBudgets = if (resolvedTag != null) {
            emptyList()
        } else {
            uncoveredBudgets.filter { cat == null || it.category == cat }
        }

        if (matchedGoals.isEmpty() && matchedBudgets.isEmpty()) {
            val targetLabel = resolvedTag?.name ?: cat?.localizedName(locale) ?: if (en) "this item" else "mục này"
            val fallbackLines = (activeGoals.map { goalSummaryLine(it, tagMap, locale) } +
                uncoveredBudgets.map { budgetLine(it, locale) }).take(MAX_BUDGET_LINES)
            return QueryAnswer(
                headline = if (en) "You haven't set a goal or budget for $targetLabel." else "Bạn chưa đặt mục tiêu hay ngân sách cho $targetLabel.",
                lines = fallbackLines,
                figures = primary,
                notes = notes
            )
        }

        if (intent.period.start.isAfter(today) || intent.period.end.isBefore(today)) {
            notes.add(
                if (en) "Goals and budgets are always measured for the current day/week regardless of the requested range."
                else "Mục tiêu và ngân sách luôn tính cho ngày/tuần hiện tại, không theo khoảng ngày bạn hỏi."
            )
        }
        notes.add(
            if (en) "Recorded totals include timed sessions, unplaced durations, and the running timer; planned items are excluded."
            else "Đã ghi nhận gồm cả thời lượng có mốc giờ, chưa gắn giờ và đồng hồ đang chạy; hoạt động dự kiến không được tính."
        )

        val combinedLines = (matchedGoals.map { goalSummaryLine(it, tagMap, locale) } +
            matchedBudgets.map { budgetLine(it, locale) }).take(MAX_BUDGET_LINES)

        val headline = when {
            matchedGoals.size == 1 && matchedBudgets.isEmpty() -> {
                val s = matchedGoals[0]
                val p = s.progress!!
                val math = GoalDisplayMath.from(p.usedSeconds, p.targetSeconds, locale)
                val periodStr = if (en) {
                    if (s.latest.period == GoalPeriod.DAY) "day" else "week"
                } else {
                    if (s.latest.period == GoalPeriod.DAY) "ngày" else "tuần"
                }
                val statusStr = if (en) {
                    when {
                        s.latest.kind == GoalKind.MIN && p.met -> "target met"
                        s.latest.kind == GoalKind.MIN && math.remainingMinutes > 0L -> "${math.remainingLabel} short"
                        s.latest.kind == GoalKind.MIN -> "< 1m short"
                        p.overSeconds > 0L -> if (math.overMinutes > 0L) "over by ${math.overLabel}" else "over by < 1m"
                        else -> "${math.remainingLabel} left"
                    }
                } else {
                    when {
                        s.latest.kind == GoalKind.MIN && p.met -> "đã đạt mục tiêu"
                        s.latest.kind == GoalKind.MIN && math.remainingMinutes > 0L -> "còn thiếu ${math.remainingLabel}"
                        s.latest.kind == GoalKind.MIN -> "còn thiếu < 1p"
                        p.overSeconds > 0L -> if (math.overMinutes > 0L) "vượt ${math.overLabel}" else "vượt < 1p"
                        else -> "còn lại ${math.remainingLabel}"
                    }
                }
                if (en) "Goal ${s.name} (${math.targetLabel}/$periodStr): recorded ${math.usedLabel}, $statusStr."
                else "Mục tiêu ${s.name} (${math.targetLabel}/$periodStr): đã ghi nhận ${math.usedLabel}, $statusStr."
            }
            matchedBudgets.size == 1 && matchedGoals.isEmpty() -> {
                val p = matchedBudgets[0]
                if (en) "Budget ${p.category.localizedName(locale)} (${p.targetFormatted(locale)}): recorded ${p.combinedUsedFormatted(locale)}, ${p.combinedDifferenceLabel(locale).lowercase(Locale.ROOT)}."
                else "Ngân sách ${p.category.displayName} (${p.targetFormatted(locale)}): đã ghi nhận ${p.combinedUsedFormatted(locale)}, ${p.combinedDifferenceLabel(locale).lowercase()}."
            }
            else -> {
                val totalCount = matchedGoals.size + matchedBudgets.size
                val alertCount = matchedGoals.count { s ->
                    val p = s.progress!!
                    s.latest.kind == GoalKind.MAX && p.overSeconds > 0L
                } + matchedBudgets.count { it.combinedIsExceeded }
                val metMinCount = matchedGoals.count { it.latest.kind == GoalKind.MIN && it.progress!!.met }
                if (en) {
                    when {
                        alertCount > 0 -> "Current goals & budgets: $totalCount items, $alertCount over limit."
                        metMinCount > 0 -> "Current goals & budgets: $totalCount items ($metMinCount minimum targets met)."
                        else -> "Current goals & budgets: $totalCount items tracked."
                    }
                } else {
                    when {
                        alertCount > 0 -> "Mục tiêu & ngân sách hiện tại: $totalCount mục, $alertCount đang vượt giới hạn."
                        metMinCount > 0 -> "Mục tiêu & ngân sách hiện tại: $totalCount mục ($metMinCount mục tiêu tối thiểu đã đạt)."
                        else -> "Mục tiêu & ngân sách hiện tại: $totalCount mục đang theo dõi."
                    }
                }
            }
        }
        return QueryAnswer(
            headline = headline,
            lines = combinedLines,
            figures = primary,
            notes = notes
        )
    }

    private fun goalSummaryLine(s: GoalRules.Summary, tagMap: Map<String, Tag>, locale: AppLocale = AppLocale.VI): String {
        val en = locale == AppLocale.EN
        val p = s.progress!!
        val math = GoalDisplayMath.from(p.usedSeconds, p.targetSeconds, locale)
        val cat = if (s.latest.targetType == GoalTargetType.TAG) {
            tagMap[s.latest.targetKey]?.category ?: TimeCategory.OTHER
        } else {
            TimeCategory.fromKeyOrDefault(s.latest.targetKey)
        }
        val periodSuffix = if (en) {
            if (s.latest.period == GoalPeriod.DAY) "/day" else "/week"
        } else {
            if (s.latest.period == GoalPeriod.DAY) "/ngày" else "/tuần"
        }
        val sign = if (s.latest.kind == GoalKind.MIN) "≥ " else "≤ "
        val status = if (en) {
            when {
                s.latest.kind == GoalKind.MIN && p.met -> "Target met"
                s.latest.kind == GoalKind.MIN && math.remainingMinutes > 0L -> "${math.remainingLabel} short"
                s.latest.kind == GoalKind.MIN -> "< 1m short"
                p.overSeconds > 0L -> if (math.overMinutes > 0L) "Over by ${math.overLabel}" else "Over by < 1m"
                else -> "${math.remainingLabel} left"
            }
        } else {
            when {
                s.latest.kind == GoalKind.MIN && p.met -> "Đạt mục tiêu"
                s.latest.kind == GoalKind.MIN && math.remainingMinutes > 0L -> "Còn thiếu ${math.remainingLabel}"
                s.latest.kind == GoalKind.MIN -> "Còn thiếu < 1p"
                p.overSeconds > 0L -> if (math.overMinutes > 0L) "Vượt ${math.overLabel}" else "Vượt < 1p"
                else -> "Còn ${math.remainingLabel}"
            }
        }
        return "${cat.emoji} ${s.name}: ${math.usedLabel} / $sign${math.targetLabel}$periodSuffix — $status"
    }

    private const val MAX_BUDGET_LINES = 6

    private fun budgetLine(p: com.timewallet.mvp.domain.model.TimeBudgetProgress, locale: AppLocale = AppLocale.VI): String =
        "${p.category.emoji} ${p.category.localizedName(locale)}: ${p.recordedSummary(locale)} / ${p.targetFormatted(locale)} — ${p.combinedDifferenceLabel(locale)}"

    fun aggregate(
        period: QueryPeriod,
        records: List<LedgerRecord>,
        zoneId: ZoneId,
        nowEpochMs: Long,
        activeTimer: ActiveTimerSession?
    ): PeriodFigures {
        var timed = 0L
        var untimed = 0L
        var planned = 0L
        val timedBy = mutableMapOf<TimeCategory, Long>()
        val untimedBy = mutableMapOf<TimeCategory, Long>()
        val plannedBy = mutableMapOf<TimeCategory, Long>()

        var d = period.start
        while (!d.isAfter(period.end)) {
            val s = LedgerAnalyticsCalculator.computeDayStats(d.toString(), records, zoneId, nowEpochMs, activeTimer)
            timed += s.timedSeconds
            untimed += s.untimedSeconds
            planned += s.plannedSeconds
            s.categoryBreakdown.forEach { timedBy.merge(it.category, it.durationSeconds, Long::plus) }
            s.untimedCategoryBreakdown.forEach { untimedBy.merge(it.category, it.durationSeconds, Long::plus) }
            s.plannedCategoryBreakdown.forEach { plannedBy.merge(it.category, it.durationSeconds, Long::plus) }
            d = d.plusDays(1)
        }
        return PeriodFigures(period, timed, untimed, planned, timedBy, untimedBy, plannedBy)
    }

    // ------------------------------------------------------------------ đơn kỳ

    private fun totalAnswer(
        intent: QueryIntent,
        f: PeriodFigures,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val lines = mutableListOf<String>()
        topCategories(f).take(3).forEach { (c, s) -> lines.add("${c.emoji} ${c.localizedName(locale)}: ${fmt(s, locale)}") }
        if (f.untimedSeconds > 0L) {
            lines.add(
                if (en) "Unplaced: ${fmt(f.untimedSeconds, locale)} (separate)"
                else "Chưa gắn giờ: ${fmt(f.untimedSeconds, locale)} (tách riêng)"
            )
        }
        if (f.plannedSeconds > 0L) {
            lines.add(if (en) "Planned: ${fmt(f.plannedSeconds, locale)}" else "Dự kiến: ${fmt(f.plannedSeconds, locale)}")
        }
        val periodTxt = cap(intent.period.localizedLabel(locale))
        return QueryAnswer(
            headline = if (en) "$periodTxt: ${fmt(f.timedSeconds, locale)} timed." else "$periodTxt: ${fmt(f.timedSeconds, locale)} có mốc giờ.",
            lines = lines,
            figures = f,
            notes = notes
        )
    }

    private fun categoryAnswer(
        intent: QueryIntent,
        f: PeriodFigures,
        cat: TimeCategory,
        records: List<LedgerRecord>,
        tags: List<Tag>,
        zoneId: ZoneId,
        nowEpochMs: Long,
        activeTimer: ActiveTimerSession?,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val timed = f.timedByCategory[cat] ?: 0L
        val untimed = f.untimedByCategory[cat] ?: 0L
        val planned = f.plannedByCategory[cat] ?: 0L
        val totalActual = timed + untimed
        val catName = cat.localizedName(locale)
        val lines = mutableListOf<String>()
        if (untimed > 0L) {
            lines.add(if (en) "Unplaced: ${fmt(untimed, locale)} (separate)" else "Chưa gắn giờ: ${fmt(untimed, locale)} (tách riêng)")
        }
        if (planned > 0L) {
            lines.add(if (en) "Planned: ${fmt(planned, locale)} (not counted as actual)" else "Dự kiến: ${fmt(planned, locale)} (chưa tính vào thực tế)")
        }

        val activeTags = tags.filter { !it.isArchived }
        if (activeTags.isNotEmpty() && totalActual > 0L) {
            val byTag = computeTagTotalsInPeriod(
                period = intent.period,
                records = records,
                tags = activeTags,
                categoryFilter = cat,
                nowEpochMs = nowEpochMs,
                activeTimer = activeTimer,
                zoneId = zoneId
            )
            if (byTag.taggedActualSeconds.isNotEmpty()) {
                val tagParts = byTag.taggedActualSeconds.entries
                    .sortedByDescending { it.value }
                    .take(4)
                    .mapNotNull { (tid, sec) ->
                        val tName = activeTags.firstOrNull { it.id == tid }?.name ?: return@mapNotNull null
                        "$tName ${fmt(sec, locale)}"
                    }
                val parts = tagParts.toMutableList()
                if (byTag.untaggedActualSeconds > 0L) {
                    parts += if (en) "untagged ${fmt(byTag.untaggedActualSeconds, locale)}"
                    else "chưa gắn tag ${fmt(byTag.untaggedActualSeconds, locale)}"
                }
                if (parts.isNotEmpty()) {
                    lines.add(
                        if (en) "In $catName (${fmt(totalActual, locale)} actual): ${parts.joinToString(" · ")}"
                        else "Trong $catName (${fmt(totalActual, locale)} thực tế): ${parts.joinToString(" · ")}"
                    )
                }
            }
        }

        val periodTxt = cap(intent.period.localizedLabel(locale))
        val head = if (timed == 0L && untimed == 0L && planned == 0L) {
            if (en) "$periodTxt: no records for $catName." else "$periodTxt: chưa có bản ghi $catName."
        } else {
            if (en) "$periodTxt — $catName: ${fmt(timed, locale)} timed." else "$periodTxt — $catName: ${fmt(timed, locale)} có mốc giờ."
        }
        return QueryAnswer(head, lines, f, notes = notes)
    }

    private data class PeriodTagBreakdown(
        val taggedActualSeconds: Map<String, Long>,
        val taggedTimedSeconds: Map<String, Long>,
        val taggedUntimedSeconds: Map<String, Long>,
        val taggedPlannedSeconds: Map<String, Long>,
        val untaggedActualSeconds: Long
    )

    private fun resolveTargetTag(intent: QueryIntent, tags: List<Tag>): Tag? {
        val active = tags.filter { !it.isArchived }
        intent.tagId?.let { id -> active.firstOrNull { it.id == id }?.let { return it } }
        intent.tagName?.let { name ->
            val key = TagRules.nameKey(name)
            if (key.isNotEmpty()) {
                active.firstOrNull { it.nameKey == key }?.let { return it }
            }
        }
        return null
    }

    private fun computeTagTotalsInPeriod(
        period: QueryPeriod,
        records: List<LedgerRecord>,
        tags: List<Tag>,
        categoryFilter: TimeCategory?,
        nowEpochMs: Long,
        activeTimer: ActiveTimerSession?,
        zoneId: ZoneId
    ): PeriodTagBreakdown {
        val taggedTimed = mutableMapOf<String, Long>()
        val taggedUntimed = mutableMapOf<String, Long>()
        val taggedPlanned = mutableMapOf<String, Long>()
        var untaggedTimed = 0L
        var untaggedUntimed = 0L

        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        var day = period.start
        while (!day.isAfter(period.end)) {
            val dayStr = day.toString()
            val isFuture = day.isAfter(today)
            val dayStartMs = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dayEndMs = day.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val pastCutoffMs = if (isFuture) dayStartMs else min(nowEpochMs, dayEndMs)

            // Theo tagId: khử trùng lặp khoảng thời gian trên từng tag nếu có hai phiên giao nhau cùng tag.
            val timedIntervalsByTag = mutableMapOf<String?, MutableList<Pair<Long, Long>>>()

            for (r in records) {
                if (r.isCancelled || r.isNeedsReconciliation) continue
                if (categoryFilter != null && r.category != categoryFilter) continue
                val tid = r.tagId?.takeIf { id -> tags.any { it.id == id } }
                if (r.startedAt != null && r.endedAt != null) {
                    val s = r.startedAt
                    val e = r.endedAt
                    if (e <= dayStartMs - 1000L || s >= dayEndMs + 1000L) continue
                    val isPlan = r.layer == TimeLayer.PLANNED || r.status.equals("PLANNED", ignoreCase = true) || s >= pastCutoffMs
                    if (isPlan) {
                        val clippedStart = max(s, dayStartMs)
                        val clippedEnd = min(e, dayEndMs)
                        if (clippedEnd > clippedStart && tid != null) {
                            taggedPlanned[tid] = (taggedPlanned[tid] ?: 0L) + ((clippedEnd - clippedStart) / 1000L)
                        }
                    } else {
                        val cutoffMs = min(nowEpochMs, r.confirmedCutoffEpochMsAt(nowEpochMs))
                        val confEnd = min(cutoffMs, e)
                        val cs = max(s, dayStartMs)
                        val ce = min(min(confEnd, dayEndMs), nowEpochMs)
                        if (ce > cs) {
                            timedIntervalsByTag.getOrPut(tid) { mutableListOf() }.add(cs to ce)
                        }
                    }
                } else if (!isFuture && r.date == dayStr) {
                    val isPlan = r.layer == TimeLayer.PLANNED || r.status.equals("PLANNED", ignoreCase = true)
                    if (isPlan) {
                        if (tid != null) taggedPlanned[tid] = (taggedPlanned[tid] ?: 0L) + r.durationSeconds
                    } else {
                        if (tid != null) taggedUntimed[tid] = (taggedUntimed[tid] ?: 0L) + r.durationSeconds
                        else untaggedUntimed += r.durationSeconds
                    }
                }
            }

            if (activeTimer != null && activeTimer.startedAtEpochMs < nowEpochMs && pastCutoffMs > dayStartMs) {
                val tCat = TimeCategory.fromKeyOrDefault(activeTimer.categoryKey)
                if (categoryFilter == null || tCat == categoryFilter) {
                    val tid = activeTimer.tagId?.takeIf { id -> tags.any { it.id == id } }
                    val cs = max(activeTimer.startedAtEpochMs, dayStartMs)
                    val ce = min(nowEpochMs, dayEndMs)
                    if (ce > cs) {
                        timedIntervalsByTag.getOrPut(tid) { mutableListOf() }.add(cs to ce)
                    }
                }
            }

            for ((tid, spans) in timedIntervalsByTag) {
                val secs = unionIntervalSeconds(spans)
                if (secs <= 0L) continue
                if (tid != null) {
                    taggedTimed[tid] = (taggedTimed[tid] ?: 0L) + secs
                } else {
                    untaggedTimed += secs
                }
            }
            day = day.plusDays(1)
        }

        val taggedActual = mutableMapOf<String, Long>()
        for (tid in taggedTimed.keys + taggedUntimed.keys) {
            taggedActual[tid] = (taggedTimed[tid] ?: 0L) + (taggedUntimed[tid] ?: 0L)
        }
        return PeriodTagBreakdown(
            taggedActualSeconds = taggedActual,
            taggedTimedSeconds = taggedTimed,
            taggedUntimedSeconds = taggedUntimed,
            taggedPlannedSeconds = taggedPlanned,
            untaggedActualSeconds = untaggedTimed + untaggedUntimed
        )
    }

    private fun unionIntervalSeconds(spans: List<Pair<Long, Long>>): Long {
        if (spans.isEmpty()) return 0L
        val sorted = spans.sortedBy { it.first }
        var totalMs = 0L
        var curS = sorted[0].first
        var curE = sorted[0].second
        for (i in 1 until sorted.size) {
            val (ns, ne) = sorted[i]
            if (ns <= curE) {
                if (ne > curE) curE = ne
            } else {
                totalMs += (curE - curS).coerceAtLeast(0L)
                curS = ns
                curE = ne
            }
        }
        totalMs += (curE - curS).coerceAtLeast(0L)
        return totalMs / 1000L
    }

    private fun tagAnswer(
        intent: QueryIntent,
        primary: PeriodFigures,
        compare: PeriodFigures?,
        records: List<LedgerRecord>,
        resolvedTag: Tag?,
        tags: List<Tag>,
        zoneId: ZoneId,
        nowEpochMs: Long,
        activeTimer: ActiveTimerSession?,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        if (resolvedTag == null) {
            val label = intent.tagName.orEmpty().trim()
            return QueryAnswer(
                headline = if (en) "No active tag named \"$label\" found." else "Chưa tìm thấy Tag \"$label\" đang hoạt động.",
                lines = listOf(
                    if (en) "Create a tag in Settings › Tag Management or query total time by category."
                    else "Bạn có thể tạo Tag trong Cài đặt › Quản lý Tag hoặc hỏi tổng thời gian theo danh mục."
                ),
                figures = primary,
                compareFigures = compare,
                notes = notes
            )
        }
        val activeTags = tags.filter { !it.isArchived }
        val cat = resolvedTag.category
        val periodStats = computeTagTotalsInPeriod(
            period = intent.period,
            records = records,
            tags = activeTags,
            categoryFilter = null,
            nowEpochMs = nowEpochMs,
            activeTimer = activeTimer,
            zoneId = zoneId
        )
        val catPeriodStats = computeTagTotalsInPeriod(
            period = intent.period,
            records = records,
            tags = activeTags,
            categoryFilter = cat,
            nowEpochMs = nowEpochMs,
            activeTimer = activeTimer,
            zoneId = zoneId
        )

        val tagTimed = periodStats.taggedTimedSeconds[resolvedTag.id] ?: 0L
        val tagUntimed = periodStats.taggedUntimedSeconds[resolvedTag.id] ?: 0L
        val tagActual = tagTimed + tagUntimed
        val tagPlanned = periodStats.taggedPlannedSeconds[resolvedTag.id] ?: 0L

        val catTimed = primary.timedByCategory[cat] ?: 0L
        val catUntimed = primary.untimedByCategory[cat] ?: 0L
        val catActual = catTimed + catUntimed
        val untaggedInCat = catPeriodStats.untaggedActualSeconds
        val otherTaggedInCat = (catActual - (catPeriodStats.taggedActualSeconds[resolvedTag.id] ?: 0L) - untaggedInCat).coerceAtLeast(0L)

        val lines = mutableListOf<String>()
        if (tagTimed > 0L) {
            lines += if (en) "${resolvedTag.name} (timed): ${fmt(tagTimed, locale)}" else "${resolvedTag.name} (có mốc giờ): ${fmt(tagTimed, locale)}"
        }
        if (tagUntimed > 0L) {
            lines += if (en) "${resolvedTag.name} (unplaced): ${fmt(tagUntimed, locale)}" else "${resolvedTag.name} (chưa gắn giờ): ${fmt(tagUntimed, locale)}"
        }
        if (tagPlanned > 0L) {
            lines += if (en) "${resolvedTag.name} planned: ${fmt(tagPlanned, locale)} (not counted as actual)"
            else "${resolvedTag.name} dự kiến: ${fmt(tagPlanned, locale)} (chưa tính vào thực tế)"
        }

        if (catActual > 0L) {
            val parts = buildList {
                add(if (en) "${fmt(tagActual, locale)} tagged ${resolvedTag.name}" else "${fmt(tagActual, locale)} mang tag ${resolvedTag.name}")
                if (untaggedInCat > 0L) {
                    add(if (en) "${fmt(untaggedInCat, locale)} untagged" else "${fmt(untaggedInCat, locale)} chưa phân loại / chưa gắn tag")
                }
                if (otherTaggedInCat > 0L) {
                    add(if (en) "${fmt(otherTaggedInCat, locale)} other tags" else "${fmt(otherTaggedInCat, locale)} mang tag khác")
                }
            }
            val catName = cat.localizedName(locale)
            lines += if (en) "Total $catName: ${fmt(catActual, locale)} (${parts.joinToString(", ")})"
            else "Tổng $catName: ${fmt(catActual, locale)} (${parts.joinToString(", ")})"
        }

        if (compare != null) {
            val prevStats = computeTagTotalsInPeriod(
                period = compare.period,
                records = records,
                tags = activeTags,
                categoryFilter = null,
                nowEpochMs = nowEpochMs,
                activeTimer = activeTimer,
                zoneId = zoneId
            )
            val prevActual = prevStats.taggedActualSeconds[resolvedTag.id] ?: 0L
            lines += "${cap(compare.period.localizedLabel(locale))}: ${fmt(prevActual, locale)}"
            lines += deltaLine(tagActual, prevActual, locale)
        }

        val periodTxt = cap(intent.period.localizedLabel(locale))
        val head = if (tagActual > 0L) {
            if (en) "$periodTxt — Tag ${resolvedTag.name}: ${fmt(tagActual, locale)} actual."
            else "$periodTxt — Tag ${resolvedTag.name}: ${fmt(tagActual, locale)} thực tế."
        } else {
            if (en) "$periodTxt: no actual time logged with tag ${resolvedTag.name}."
            else "$periodTxt: chưa ghi nhận thực tế mang tag ${resolvedTag.name}."
        }
        val cleanNotes = notes.filterNot { it.startsWith("Đã ghi nhận ") || it.startsWith("Recorded ") }
        return QueryAnswer(
            headline = head,
            lines = lines.ifEmpty {
                listOf(
                    if (en) "No actual or planned sessions found for Tag ${resolvedTag.name}."
                    else "Chưa có phiên thực tế hay dự kiến nào cho Tag ${resolvedTag.name}."
                )
            },
            figures = primary,
            compareFigures = compare,
            notes = cleanNotes
        )
    }

    private fun typicalWindowAnswer(
        intent: QueryIntent,
        primary: PeriodFigures,
        records: List<LedgerRecord>,
        resolvedTag: Tag?,
        zoneId: ZoneId,
        nowEpochMs: Long,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val filterCat = intent.category ?: resolvedTag?.category
        val subjectLabel = when {
            resolvedTag != null -> "Tag ${resolvedTag.name}"
            filterCat != null -> filterCat.localizedName(locale)
            else -> if (en) "all activities" else "các hoạt động"
        }
        val startMs = intent.period.start.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = min(nowEpochMs, intent.period.end.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli())

        val hourSeconds = LongArray(24)
        var sessionCount = 0
        var totalTimedSeconds = 0L

        for (r in records) {
            if (r.isCancelled || r.isNeedsReconciliation) continue
            if (r.layer != TimeLayer.MEASURED && r.layer != TimeLayer.REPORTED_TIMED) continue
            if (resolvedTag != null) {
                if (r.tagId != resolvedTag.id) continue
            } else if (filterCat != null) {
                if (r.category != filterCat) continue
            }
            val rs = r.startedAt ?: continue
            val re = r.endedAt ?: continue
            val cs = max(rs, startMs)
            val ce = min(re, endMs)
            if (ce <= cs) continue
            sessionCount++
            totalTimedSeconds += (ce - cs) / 1000L

            var cursor = cs
            while (cursor < ce) {
                val z = Instant.ofEpochMilli(cursor).atZone(zoneId)
                val nextHourMs = z.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli()
                val sliceEnd = min(ce, nextHourMs)
                val sec = ((sliceEnd - cursor) / 1000L).coerceAtLeast(0L)
                hourSeconds[z.hour] += sec
                cursor = sliceEnd
            }
        }

        val periodTxt = intent.period.localizedLabel(locale)
        if (sessionCount == 0 || totalTimedSeconds <= 0L) {
            return QueryAnswer(
                headline = if (en) "${cap(periodTxt)}: not enough timed sessions for $subjectLabel."
                else "${cap(periodTxt)}: chưa đủ phiên có mốc giờ cho $subjectLabel.",
                lines = listOf(
                    if (en) "Record or run the timer for a few sessions so Wally can spot your usual time window."
                    else "Hãy ghi nhận hoặc bấm giờ vài phiên để Wally nhận diện khung giờ thường gặp."
                ),
                figures = primary,
                notes = notes
            )
        }

        var bestHour = 0
        var bestTwoHourSec = -1L
        for (h in 0..22) {
            val pairSec = hourSeconds[h] + hourSeconds[h + 1]
            if (pairSec > bestTwoHourSec) {
                bestTwoHourSec = pairSec
                bestHour = h
            }
        }
        val windowLabel = "${"%02d:00".format(bestHour)}–${"%02d:00".format(bestHour + 2)}"
        val bandTotals = listOf(
            (if (en) "Morning (06:00–12:00)" else "Buổi sáng (06:00–12:00)") to (6 until 12).sumOf { hourSeconds[it] },
            (if (en) "Afternoon (12:00–18:00)" else "Buổi chiều (12:00–18:00)") to (12 until 18).sumOf { hourSeconds[it] },
            (if (en) "Evening (18:00–22:00)" else "Buổi tối (18:00–22:00)") to (18 until 22).sumOf { hourSeconds[it] },
            (if (en) "Night / Early (22:00–06:00)" else "Đêm/sớm (22:00–06:00)") to ((22..23).sumOf { hourSeconds[it] } + (0 until 6).sumOf { hourSeconds[it] })
        ).filter { it.second > 0L }.sortedByDescending { it.second }

        val lines = mutableListOf(
            if (en) "Total timed $subjectLabel: ${fmt(totalTimedSeconds, locale)} ($sessionCount sessions in $periodTxt)."
            else "Tổng $subjectLabel có mốc giờ: ${fmt(totalTimedSeconds, locale)} ($sessionCount phiên trong $periodTxt)."
        )
        bandTotals.take(3).forEach { (band, secs) ->
            lines += "$band: ${fmt(secs, locale)}"
        }
        return QueryAnswer(
            headline = if (en) "Usual window for $subjectLabel: $windowLabel." else "Khung giờ thường $subjectLabel: $windowLabel.",
            lines = lines,
            figures = primary,
            notes = notes
        )
    }

    private fun untimedAnswer(
        intent: QueryIntent,
        f: PeriodFigures,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val cat = intent.category
        val total = if (cat != null) f.untimedByCategory[cat] ?: 0L else f.untimedSeconds
        val lines = f.untimedByCategory.entries.sortedByDescending { it.value }
            .filter { cat == null || it.key == cat }
            .map { "${it.key.emoji} ${it.key.localizedName(locale)}: ${fmt(it.value, locale)}" }
        val periodTxt = cap(intent.period.localizedLabel(locale))
        val head = if (total == 0L) {
            if (en) "$periodTxt: no unplaced duration." else "$periodTxt: không có thời lượng chưa gắn giờ."
        } else {
            if (en) "$periodTxt: ${fmt(total, locale)} unplaced." else "$periodTxt: ${fmt(total, locale)} chưa gắn giờ."
        }
        return QueryAnswer(head, lines, f, notes = notes.filterNot { it.startsWith("Đã ghi nhận ") || it.startsWith("Recorded ") })
    }

    private fun plannedAnswer(
        intent: QueryIntent,
        f: PeriodFigures,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val cat = intent.category
        val total = if (cat != null) f.plannedByCategory[cat] ?: 0L else f.plannedSeconds
        val lines = f.plannedByCategory.entries.sortedByDescending { it.value }
            .filter { cat == null || it.key == cat }
            .map { "${it.key.emoji} ${it.key.localizedName(locale)}: ${fmt(it.value, locale)}" }
        val periodTxt = cap(intent.period.localizedLabel(locale))
        val head = if (total == 0L) {
            if (en) "$periodTxt: no planned activities." else "$periodTxt: chưa có hoạt động dự kiến."
        } else {
            if (en) "$periodTxt: ${fmt(total, locale)} planned (not counted toward elapsed time)."
            else "$periodTxt: ${fmt(total, locale)} dự kiến (chưa tính vào thời gian đã dùng)."
        }
        return QueryAnswer(head, lines, f, notes = notes)
    }

    private fun rankAnswer(
        intent: QueryIntent,
        f: PeriodFigures,
        top: Boolean,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val periodTxt = cap(intent.period.localizedLabel(locale))
        val ranked = topCategories(f)
        if (ranked.isEmpty()) {
            return QueryAnswer(
                if (en) "$periodTxt: no timed sessions to rank yet." else "$periodTxt: chưa có thời gian có mốc giờ để xếp hạng.",
                emptyList(),
                f,
                notes = notes
            )
        }
        val (c, s) = if (top) ranked.first() else ranked.last()
        val lines = ranked.take(5).map { "${it.first.emoji} ${it.first.localizedName(locale)}: ${fmt(it.second, locale)}" }
        val head = if (en) {
            val adj = if (top) "highest" else "lowest"
            "$periodTxt: ${c.localizedName(locale)} is $adj (${fmt(s, locale)})."
        } else {
            val word = if (top) "nhiều nhất" else "ít nhất"
            "$periodTxt: ${c.displayName} $word (${fmt(s, locale)})."
        }
        return QueryAnswer(head, lines, f, notes = notes)
    }

    private fun breakdownAnswer(
        intent: QueryIntent,
        f: PeriodFigures,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val lines = mutableListOf<String>()
        val denom = f.timedSeconds.coerceAtLeast(1L).toDouble()
        topCategories(f).forEach { (c, s) ->
            lines.add("${c.emoji} ${c.localizedName(locale)}: ${fmt(s, locale)} (${(s * 100.0 / denom).roundToInt()}%)")
        }
        if (f.untimedSeconds > 0L) {
            lines.add(if (en) "Unplaced: ${fmt(f.untimedSeconds, locale)} (separate)" else "Chưa gắn giờ: ${fmt(f.untimedSeconds, locale)} (tách riêng)")
        }
        if (f.plannedSeconds > 0L) {
            lines.add(if (en) "Planned: ${fmt(f.plannedSeconds, locale)}" else "Dự kiến: ${fmt(f.plannedSeconds, locale)}")
        }
        val periodTxt = cap(intent.period.localizedLabel(locale))
        return QueryAnswer(
            if (en) "$periodTxt: ${fmt(f.timedSeconds, locale)} timed." else "$periodTxt: ${fmt(f.timedSeconds, locale)} có mốc giờ.",
            lines,
            f,
            notes = notes
        )
    }

    // ------------------------------------------------------------------ so sánh kỳ

    private fun buildComparison(
        intent: QueryIntent,
        a: PeriodFigures,
        b: PeriodFigures,
        notes: List<String>,
        locale: AppLocale = AppLocale.VI
    ): QueryAnswer {
        val en = locale == AppLocale.EN
        val pALabel = intent.period.localizedLabel(locale)
        val pBLabel = intent.compareTo!!.localizedLabel(locale)
        if (!a.hasAnyData && !b.hasAnyData) {
            return QueryAnswer(
                if (en) "No data recorded in $pALabel and $pBLabel." else "Chưa có dữ liệu trong $pALabel và $pBLabel.",
                emptyList(), a, b, notes
            )
        }
        val cat = intent.category
        val lines = mutableListOf<String>()
        val metricValue: (PeriodFigures) -> Long = { f ->
            when (intent.metric) {
                QueryMetric.UNTIMED -> if (cat != null) f.untimedByCategory[cat] ?: 0L else f.untimedSeconds
                QueryMetric.PLANNED -> if (cat != null) f.plannedByCategory[cat] ?: 0L else f.plannedSeconds
                else -> if (cat != null) f.timedByCategory[cat] ?: 0L else f.timedSeconds
            }
        }
        val x = metricValue(a)
        val y = metricValue(b)
        val what = when (intent.metric) {
            QueryMetric.UNTIMED -> if (en) "unplaced" else "chưa gắn giờ"
            QueryMetric.PLANNED -> if (en) "planned" else "dự kiến"
            else -> if (en) "timed" else "có mốc giờ"
        } + (cat?.let { " (${it.localizedName(locale)})" } ?: "")

        lines.add("${cap(pALabel)}: ${fmt(x, locale)}")
        lines.add("${cap(pBLabel)}: ${fmt(y, locale)}")
        lines.add(deltaLine(x, y, locale))

        val perCategory = cat == null && (intent.metric == QueryMetric.BREAKDOWN ||
            intent.metric == QueryMetric.TOP_CATEGORY || intent.metric == QueryMetric.LEAST_CATEGORY)
        if (perCategory) {
            val cats = (a.timedByCategory.keys + b.timedByCategory.keys).sortedByDescending {
                (a.timedByCategory[it] ?: 0L) + (b.timedByCategory[it] ?: 0L)
            }
            cats.forEach { c ->
                val ca = a.timedByCategory[c] ?: 0L
                val cb = b.timedByCategory[c] ?: 0L
                val vs = if (en) "vs" else "so với"
                lines.add("${c.emoji} ${c.localizedName(locale)}: ${fmt(ca, locale)} $vs ${fmt(cb, locale)} (${signed(ca - cb, locale)})")
            }
        }

        val c = notes.toMutableList()
        if (y == 0L && x > 0L) {
            c.add(
                if (en) "${cap(pBLabel)} has no baseline data for comparison."
                else "${cap(pBLabel)} chưa có dữ liệu để so sánh."
            )
        }
        return QueryAnswer(
            headline = if (en) "Compare $pALabel vs $pBLabel — $what" else "So sánh $pALabel với $pBLabel — $what",
            lines = lines,
            figures = a,
            compareFigures = b,
            notes = c
        )
    }

    private fun deltaLine(x: Long, y: Long, locale: AppLocale = AppLocale.VI): String {
        val en = locale == AppLocale.EN
        val diff = x - y
        if (y == 0L) {
            return if (en) "Difference: ${signed(diff, locale)} (no baseline data for % change)"
            else "Chênh lệch: ${signed(diff, locale)} (kỳ so sánh chưa có dữ liệu nên không tính phần trăm)"
        }
        val pct = (diff * 100.0 / y).roundToInt()
        val sign = if (pct > 0) "+" else ""
        return if (en) "Difference: ${signed(diff, locale)} ($sign$pct%)"
        else "Chênh lệch: ${signed(diff, locale)} ($sign$pct%)"
    }

    // ------------------------------------------------------------------ tiện ích

    private fun topCategories(f: PeriodFigures): List<Pair<TimeCategory, Long>> =
        f.timedByCategory.entries.filter { it.value > 0L }.sortedByDescending { it.value }.map { it.key to it.value }

    private fun signed(seconds: Long, locale: AppLocale = AppLocale.VI): String = when {
        seconds > 0L -> "+${fmt(seconds, locale)}"
        seconds < 0L -> "-${fmt(abs(seconds), locale)}"
        else -> "0${AppTimeFormat.minuteSuffix(locale)}"
    }

    fun fmt(seconds: Long, locale: AppLocale = AppLocale.VI): String =
        if (seconds <= 0L) "0${AppTimeFormat.minuteSuffix(locale)}"
        else LedgerAnalyticsCalculator.formatCompactDurationSeconds(seconds, locale)

    private fun cap(s: String): String = s.replaceFirstChar { it.uppercase() }
}

/** Thẻ trả lời hiển thị trong tab Chat (chỉ trong RAM, không lưu Room). */
data class ChatAnswer(
    val question: String,
    val headline: String,
    val lines: List<String> = emptyList(),
    val notes: List<String> = emptyList(),
    val isClarification: Boolean = false,
    val suggestions: List<String> = emptyList(),
    /** Nhãn tiêu đề thẻ; null = dùng nhãn mặc định theo loại. */
    val label: String? = null,
    /** v1.0.8: thẻ nêu trạng thái giao dịch tại một thời điểm (số đề xuất đang chờ...); bị xóa khi danh sách đề xuất đổi. */
    val isTransactionStatus: Boolean = false,
    /** v2.2.3: token hoàn tác khi vừa duyệt gắn/đổi/bỏ Tag cho một phiên cũ ngay trong Chat. */
    val undoToken: TagAssignmentUndoToken? = null
) {
    companion object {
        fun fromQuery(question: String, answer: QueryAnswer) =
            ChatAnswer(question, answer.headline, answer.lines, answer.notes)

        fun clarification(question: String, message: String, suggestions: List<String>) =
            ChatAnswer(question, message, isClarification = true, suggestions = suggestions)
    }
}

/**
 * Một mục hội thoại đã hoàn tất trong lịch sử trò chuyện với Wally (chỉ hiển thị & lưu cục bộ ngoài sổ cái, không tự ghi bản ghi).
 */
data class ChatHistoryEntry(
    val id: String,
    val isUser: Boolean,
    val headline: String,
    val lines: List<String> = emptyList(),
    val notes: List<String> = emptyList(),
    val timeText: String = "",
    val isClarification: Boolean = false,
    val label: String? = null
)
