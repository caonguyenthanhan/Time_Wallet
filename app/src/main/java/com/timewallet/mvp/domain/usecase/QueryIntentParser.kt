package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.TimeCategory
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * AI-01 Slice B — bộ nhận diện câu hỏi số liệu bằng quy tắc (tất định, offline).
 * Thuần Kotlin: KHÔNG import mạng, DAO hay Room. Có test tĩnh kiểm tra điều này.
 *
 * WALLY API-FIRST: ViewModel KHÔNG còn gọi [ChatRouter]/[QueryIntentParser] (Cloud AI hiểu câu hỏi). File này được giữ lại
 * vì (1) các kiểu `QueryIntent/QueryPeriod/QueryMetric` là hợp đồng giữa AI và LedgerQueryEngine, (2) golden 66 và holdout 46
 * vẫn kiểm chứng bộ phân tích như hồi quy. Phần parser có thể xóa ở một đợt dọn dẹp sau khi Owner đồng ý.
 */

/** BUDGET (v1.0.6, R02): tiến độ ngân sách theo danh mục, tính bằng computeBudgetProgress chung với Tổng quan/Insights; TYPICAL_WINDOW (v2.2.3): khung giờ thường thực hiện. */
enum class QueryMetric { TOTAL, UNTIMED, PLANNED, TOP_CATEGORY, LEAST_CATEGORY, BREAKDOWN, BUDGET, TYPICAL_WINDOW }

enum class QueryPeriodKind { DAY, WEEK, MONTH, ROLLING, DATE }

data class QueryPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val label: String,
    val kind: QueryPeriodKind
) {
    val dayCount: Long get() = ChronoUnit.DAYS.between(start, end) + 1

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String {
        if (locale == AppLocale.VI) return label
        val low = label.trim().lowercase(Locale.ROOT)
        return when (low) {
            "hôm nay" -> "today"
            "hôm qua" -> "yesterday"
            "tuần này" -> "this week"
            "tuần trước" -> "last week"
            "tháng này" -> "this month"
            "tháng trước" -> "last month"
            "7 ngày qua" -> "last 7 days"
            "14 ngày qua" -> "last 14 days"
            "30 ngày qua" -> "last 30 days"
            else -> when {
                low.startsWith("ngày ") -> "on ${AppTimeFormat.shortDate(start, AppLocale.EN)}"
                low.startsWith("tuần trước đó") -> "previous week (${AppTimeFormat.shortDate(start, AppLocale.EN)}–${AppTimeFormat.shortDate(end, AppLocale.EN)})"
                low.startsWith("tháng trước đó") -> "previous month (${start.monthValue}/${start.year})"
                low.contains("ngày trước đó") -> "previous $dayCount days (${AppTimeFormat.shortDate(start, AppLocale.EN)}–${AppTimeFormat.shortDate(end, AppLocale.EN)})"
                low.startsWith("tuần ") -> "week ${AppTimeFormat.shortDate(start, AppLocale.EN)}–${AppTimeFormat.shortDate(end, AppLocale.EN)}"
                low.endsWith(" ngày qua") -> "last $dayCount days"
                else -> label
            }
        }
    }

    /** Kỳ liền trước có cùng độ dài / cùng loại (tuần -> tuần trước, tháng -> tháng trước...). */
    fun previousEquivalent(locale: AppLocale = AppLocale.VI): QueryPeriod = when (kind) {
        QueryPeriodKind.DAY -> {
            val d = start.minusDays(1)
            QueryPeriod(
                d, d,
                if (locale == AppLocale.EN) "on ${AppTimeFormat.shortDate(d, AppLocale.EN)}" else "ngày ${fmt(d)}",
                QueryPeriodKind.DATE
            )
        }
        QueryPeriodKind.WEEK -> {
            val s = start.minusWeeks(1)
            val e = s.plusDays(6)
            QueryPeriod(
                s, e,
                if (locale == AppLocale.EN) "previous week (${AppTimeFormat.shortDate(s, AppLocale.EN)}–${AppTimeFormat.shortDate(e, AppLocale.EN)})"
                else "tuần trước đó (${fmt(s)}–${fmt(e)})",
                QueryPeriodKind.WEEK
            )
        }
        QueryPeriodKind.MONTH -> {
            val s = start.minusMonths(1).withDayOfMonth(1)
            val e = s.withDayOfMonth(s.lengthOfMonth())
            QueryPeriod(
                s, e,
                if (locale == AppLocale.EN) "previous month (${s.monthValue}/${s.year})" else "tháng trước đó (${s.monthValue}/${s.year})",
                QueryPeriodKind.MONTH
            )
        }
        QueryPeriodKind.ROLLING, QueryPeriodKind.DATE -> {
            val n = dayCount
            val s = start.minusDays(n)
            val e = start.minusDays(1)
            QueryPeriod(
                s, e,
                if (locale == AppLocale.EN) "previous $n days (${AppTimeFormat.shortDate(s, AppLocale.EN)}–${AppTimeFormat.shortDate(e, AppLocale.EN)})"
                else "$n ngày trước đó (${fmt(s)}–${fmt(e)})",
                QueryPeriodKind.ROLLING
            )
        }
    }

    companion object {
        fun fmt(d: LocalDate): String = "%02d/%02d".format(d.dayOfMonth, d.monthValue)
    }
}

data class QueryIntent(
    val metric: QueryMetric,
    val period: QueryPeriod,
    val category: TimeCategory? = null,
    val compareTo: QueryPeriod? = null,
    val tagId: String? = null,
    val tagName: String? = null
)

/** Ngữ cảnh câu hỏi gần nhất, chỉ giữ trong RAM để hiểu câu hỏi nối tiếp ("còn tuần trước thì sao?"). */
data class QueryContext(
    val metric: QueryMetric,
    val period: QueryPeriod,
    val category: TimeCategory?,
    val tagId: String? = null,
    val tagName: String? = null
)

sealed class ChatRoute {
    /** Không phải câu hỏi: giữ nguyên luồng ghi nhận hiện có. */
    data object Write : ChatRoute()

    data class Query(val intent: QueryIntent) : ChatRoute()

    /** Câu hỏi mơ hồ / hỗn hợp / chưa hỗ trợ: hỏi lại, KHÔNG rơi vào luồng ghi. */
    data class Clarify(val message: String, val suggestions: List<String> = DEFAULT_SUGGESTIONS) : ChatRoute()

    companion object {
        val DEFAULT_SUGGESTIONS = listOf(
            "Hôm nay tôi đã dùng bao nhiêu giờ?",
            "Tuần này tôi học bao nhiêu giờ?",
            "So sánh tuần này với tuần trước"
        )
    }
}

object ChatRouter {

    /** Công tắc tính năng: false => mọi câu đi vào luồng ghi như v1.0.1. */
    const val QUERY_ENABLED: Boolean = true

    fun route(
        text: String,
        today: LocalDate,
        context: QueryContext? = null,
        queryEnabled: Boolean = QUERY_ENABLED,
        locale: AppLocale = AppLocale.VI
    ): ChatRoute {
        if (!queryEnabled) return ChatRoute.Write
        return QueryIntentParser.parse(text, today, context, locale)
    }
}

object QueryIntentParser {

    private val vi = Locale("vi", "VN")
    private const val MAX_PERIOD_DAYS = 93L

    private val questionMarkerRegex = Rx.ascii(
        """\?|bao nhiêu|bao lâu|mấy\s+(?:giờ|tiếng|phút)|so với|so sánh|nhiều nhất|ít nhất|lâu nhất|how much|how long|how many|compare|vs\.?|versus|most\s+time|least\s+time|breakdown"""
    )
    private val reportStartRegex = Rx.ascii(
        """^(?:cho (?:tôi|mình) )?(?:xem )?(?:báo cáo|tổng kết|thống kê|tóm tắt)\s+(?:hôm nay|hôm qua|hôm kia|tuần|tháng|ngày)|^(?:cho (?:tôi|mình) )?xem\s+(?:hôm nay|hôm qua|hôm kia|tuần (?:này|trước|rồi)|tháng (?:này|trước|rồi)|\d{1,3} ngày)|^(?:show\s+me\s+|give\s+me\s+)?(?:report|summary|stats|breakdown)\s+(?:for\s+)?(?:today|yesterday|this\s+week|last\s+week|this\s+month|last\s+month|past\s+\d{1,3}\s+days|\d{1,3}\s+days)"""
    )
    private val followUpRegex = Rx.ascii("""^(?:thế |vậy )?còn (?!lại)|thì sao|^(?:and\s+)?(?:how|what)\s+about\b""")
    private val compareWordRegex = Rx.ascii("""so với|so sánh|\bhơn\b|ít hơn|nhiều hơn|\bcompare\b|\bversus\b|\bvs\.?\b|\bmore\s+than\b|\bless\s+than\b""")
    private val previousPeriodWordRegex = Rx.ascii("""kỳ trước|kì trước|trước đó|lần trước|previous\s+period|prior\s+(?:week|month|period)""")
    private val unsupportedRegex = Rx.ascii(
        """thứ (?:hai|ba|tư|năm|sáu|bảy)|chủ nhật|năm nay|năm ngoái|ngân sách|mục tiêu|\bthis\s+year\b|\blast\s+year\b"""
    )
    private val reportWordsRegex = Rx.ascii("""báo cáo|tổng kết|thống kê|tóm tắt|report|summary|stats|breakdown""")

    private data class PeriodHit(val range: IntRange, val period: QueryPeriod)

    fun parse(
        text: String,
        today: LocalDate,
        context: QueryContext? = null,
        locale: AppLocale = AppLocale.VI
    ): ChatRoute {
        val n = normalize(text)
        if (n.isEmpty()) return ChatRoute.Write

        val isFollowUp = context != null && followUpRegex.containsMatchIn(n)
        val isQuestion = questionMarkerRegex.containsMatchIn(n) || reportStartRegex.containsMatchIn(n) || isFollowUp
        if (!isQuestion) return ChatRoute.Write

        // Câu hỗn hợp: vừa có thời lượng/mốc giờ cần ghi vừa có câu hỏi => không ghi, hỏi lại.
        val stripped = stripPeriodPhrases(n)
        val hasLoggableContent =
            VietnameseChatParser.extractDurationMinutes(stripped) != null ||
                VietnameseChatParser.extractTimeRange(stripped) != null
        if (hasLoggableContent) {
            return ChatRoute.Clarify(
                locale.tr(
                    "Câu này vừa có nội dung ghi nhận vừa có câu hỏi. Hãy gửi riêng: ghi nhận trước, rồi hỏi số liệu sau. Chưa có gì được ghi.",
                    "This message mixes logging and a question. Send them separately: log first, then ask for metrics. Nothing was saved."
                )
            )
        }

        if (unsupportedRegex.containsMatchIn(n)) {
            return ChatRoute.Clarify(
                locale.tr(
                    "Chat hiện hỗ trợ hỏi theo ngày, tuần, tháng, N ngày qua hoặc một ngày cụ thể (dd/MM). Hỏi theo thứ trong tuần, theo năm hoặc ngân sách thì xem ở tab Phân tích.",
                    "Chat supports queries by day, week, month, past N days, or a specific date (dd/MM). Check Insights for weekday/yearly trends or detailed budgets."
                )
            )
        }

        val periodScan = findPeriods(n, today, locale)
        periodScan.error?.let { return ChatRoute.Clarify(it) }
        val periods = periodScan.hits.map { it.period }.distinctBy { it.start to it.end }

        val category = detectCategory(n)
        val explicitMetric = detectExplicitMetric(n)
        val hasCompareWord = compareWordRegex.containsMatchIn(n)
        val hasPreviousWord = previousPeriodWordRegex.containsMatchIn(n)

        // ---- So sánh kỳ ----
        if (hasCompareWord) {
            val metric = explicitMetric ?: context?.metric ?: QueryMetric.TOTAL
            val cat = category ?: context?.category
            return when {
                periods.size >= 2 ->
                    ChatRoute.Query(QueryIntent(metric, periods[0], cat, compareTo = periods[1]))
                periods.size == 1 && context != null && startsWithCompare(n) ->
                    ChatRoute.Query(QueryIntent(metric, context.period, cat, compareTo = periods[0]))
                periods.size == 1 && hasPreviousWord ->
                    ChatRoute.Query(QueryIntent(metric, periods[0], cat, compareTo = periods[0].previousEquivalent()))
                periods.isEmpty() && hasPreviousWord && context != null ->
                    ChatRoute.Query(QueryIntent(metric, context.period, cat, compareTo = context.period.previousEquivalent()))
                else -> ChatRoute.Clarify(
                    locale.tr(
                        "Bạn muốn so sánh khoảng thời gian nào với khoảng nào? Ví dụ: \"So sánh tuần này với tuần trước\".",
                        "Which two timeframes would you like to compare? e.g., \"Compare this week vs. last week\"."
                    )
                )
            }
        }

        // ---- Câu hỏi nối tiếp ----
        if (isFollowUp && context != null) {
            val period = periods.firstOrNull() ?: context.period
            return ChatRoute.Query(
                QueryIntent(
                    metric = explicitMetric ?: context.metric,
                    period = period,
                    category = category ?: context.category
                )
            )
        }

        // ---- Câu hỏi đơn ----
        if (periods.size >= 2) {
            return ChatRoute.Clarify(
                locale.tr(
                    "Bạn muốn xem riêng từng khoảng hay so sánh? Hãy hỏi một khoảng, hoặc nói rõ \"so sánh A với B\".",
                    "Do you want each timeframe separately or a comparison? Ask one period, or say \"compare A vs B\"."
                )
            )
        }
        val period = periods.firstOrNull()
            ?: return ChatRoute.Clarify(
                locale.tr(
                    "Bạn muốn xem khoảng thời gian nào? Ví dụ: hôm nay, hôm qua, tuần này, tuần trước, tháng này, 7 ngày qua.",
                    "Which timeframe would you like to inspect? e.g., today, yesterday, this week, last week, this month, past 7 days."
                )
            )

        val metric = explicitMetric ?: QueryMetric.TOTAL
        return ChatRoute.Query(QueryIntent(metric, period, category))
    }

    // ------------------------------------------------------------------

    private fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
            .lowercase(vi)
            .replace(Rx.ascii("""\s+"""), " ")

    private fun startsWithCompare(n: String): Boolean =
        Rx.ascii("""^(?:thế |vậy )?(?:còn )?(?:so với|so sánh|compare|vs\.?|versus)""").containsMatchIn(n)

    private fun stripPeriodPhrases(n: String): String =
        n.replace(Rx.ascii("""\d{1,3}\s*ngày\s*(?:qua|gần nhất|gần đây|vừa qua|vừa rồi|trở lại đây)"""), " ")
            .replace(Rx.ascii("""(?:past|last)\s+\d{1,3}\s+days?"""), " ")
            .replace(Rx.ascii("""\d{1,2}\s*/\s*\d{1,2}(?:\s*/\s*\d{4})?"""), " ")
            .replace(Rx.ascii("""\d{4}-\d{2}-\d{2}"""), " ")
            .replace(Rx.ascii("""ngày \d{1,2} tháng \d{1,2}"""), " ")

    private fun detectExplicitMetric(n: String): QueryMetric? = when {
        Rx.ascii("""chưa gắn giờ|chưa có giờ|không có giờ|không gắn giờ|chưa có mốc giờ|tự khai báo|untimed|unplaced""").containsMatchIn(n) ->
            QueryMetric.UNTIMED
        Rx.ascii("""dự kiến|đã lên lịch|lên kế hoạch|sắp tới|planned|scheduled|upcoming""").containsMatchIn(n) -> QueryMetric.PLANNED
        Rx.ascii("""nhiều nhất|lâu nhất|most\s+time|highest|top\s+category""").containsMatchIn(n) -> QueryMetric.TOP_CATEGORY
        Rx.ascii("""ít nhất|least\s+time|lowest""").containsMatchIn(n) -> QueryMetric.LEAST_CATEGORY
        reportWordsRegex.containsMatchIn(n) || Rx.ascii("""phân bổ|chia theo|theo danh mục|chi tiết|by\s+category|details""").containsMatchIn(n) ->
            QueryMetric.BREAKDOWN
        else -> null
    }

    private val explicitCategoryWords: List<Pair<String, TimeCategory>> = listOf(
        "công việc" to TimeCategory.WORK,
        "làm việc" to TimeCategory.WORK,
        "work" to TimeCategory.WORK,
        "học tập" to TimeCategory.LEARN,
        "learning" to TimeCategory.LEARN,
        "study" to TimeCategory.LEARN,
        "vận động" to TimeCategory.HEALTH,
        "sức khỏe" to TimeCategory.HEALTH,
        "exercise" to TimeCategory.HEALTH,
        "fitness" to TimeCategory.HEALTH,
        "sinh hoạt" to TimeCategory.LIFE,
        "daily life" to TimeCategory.LIFE,
        "nghỉ ngơi" to TimeCategory.REST,
        "rest" to TimeCategory.REST,
        "kết nối" to TimeCategory.SOCIAL,
        "social" to TimeCategory.SOCIAL,
        "giải trí" to TimeCategory.FUN,
        "entertainment" to TimeCategory.FUN
    )

    private fun detectCategory(n: String): TimeCategory? {
        for ((word, cat) in explicitCategoryWords) if (n.contains(word)) return cat
        // Bỏ các từ báo cáo để "báo cáo" không bị hiểu là danh mục Công việc.
        val forClassify = reportWordsRegex.replace(n, " ")
        val key = VietnameseChatParser.classifyCategory(forClassify)
        return if (key == "other") null else TimeCategory.fromKeyOrNull(key)
    }

    // ------------------------------------------------------------------ periods

    private data class PeriodScan(val hits: List<PeriodHit>, val error: String? = null)

    private fun findPeriods(n: String, today: LocalDate, locale: AppLocale = AppLocale.VI): PeriodScan {
        val hits = mutableListOf<PeriodHit>()
        val monday = today.with(DayOfWeek.MONDAY)

        fun add(regex: Regex, build: (MatchResult) -> QueryPeriod) {
            regex.findAll(n).forEach { hits.add(PeriodHit(it.range, build(it))) }
        }

        add(Rx.ascii("""(?<!\p{L})(?:hôm nay|today)(?!\p{L})""")) {
            QueryPeriod(today, today, locale.tr("hôm nay", "today"), QueryPeriodKind.DAY)
        }
        add(Rx.ascii("""(?<!\p{L})(?:hôm qua|yesterday)(?!\p{L})""")) {
            val d = today.minusDays(1); QueryPeriod(d, d, locale.tr("hôm qua", "yesterday"), QueryPeriodKind.DAY)
        }
        add(Rx.ascii("""(?<!\p{L})(?:hôm kia|day before yesterday)(?!\p{L})""")) {
            val d = today.minusDays(2); QueryPeriod(d, d, locale.tr("hôm kia", "2 days ago"), QueryPeriodKind.DAY)
        }
        add(Rx.ascii("""(?<!\p{L})(?:tuần này|this week)(?!\p{L})""")) {
            val s = AppTimeFormat.shortMonthDay(monday, locale)
            val e = AppTimeFormat.shortMonthDay(monday.plusDays(6), locale)
            QueryPeriod(monday, monday.plusDays(6), locale.tr("tuần này ($s–$e)", "this week ($s–$e)"), QueryPeriodKind.WEEK)
        }
        add(Rx.ascii("""(?<!\p{L})(?:tuần (?:trước|rồi|vừa rồi)|last week)(?!\p{L})""")) {
            val s = monday.minusWeeks(1)
            val ss = AppTimeFormat.shortMonthDay(s, locale)
            val es = AppTimeFormat.shortMonthDay(s.plusDays(6), locale)
            QueryPeriod(s, s.plusDays(6), locale.tr("tuần trước ($ss–$es)", "last week ($ss–$es)"), QueryPeriodKind.WEEK)
        }
        add(Rx.ascii("""(?<!\p{L})(?:tháng này|this month)(?!\p{L})""")) {
            val s = today.withDayOfMonth(1)
            QueryPeriod(s, s.withDayOfMonth(s.lengthOfMonth()), locale.tr("tháng này (${s.monthValue}/${s.year})", "this month (${s.monthValue}/${s.year})"), QueryPeriodKind.MONTH)
        }
        add(Rx.ascii("""(?<!\p{L})(?:tháng (?:trước|rồi|vừa rồi)|last month)(?!\p{L})""")) {
            val s = today.minusMonths(1).withDayOfMonth(1)
            QueryPeriod(s, s.withDayOfMonth(s.lengthOfMonth()), locale.tr("tháng trước (${s.monthValue}/${s.year})", "last month (${s.monthValue}/${s.year})"), QueryPeriodKind.MONTH)
        }
        add(Rx.ascii("""(?<!\p{L})(?:tuần qua|past week)(?!\p{L})""")) {
            QueryPeriod(today.minusDays(6), today, locale.tr("7 ngày qua", "past 7 days"), QueryPeriodKind.ROLLING)
        }
        add(Rx.ascii("""(?<!\p{L})(?:tháng qua|past month)(?!\p{L})""")) {
            QueryPeriod(today.minusDays(29), today, locale.tr("30 ngày qua", "past 30 days"), QueryPeriodKind.ROLLING)
        }

        var error: String? = null
        fun handleRollingDays(m: MatchResult, days: Long) {
            if (days < 1 || days > MAX_PERIOD_DAYS) {
                error = locale.tr("Chat hỗ trợ tối đa $MAX_PERIOD_DAYS ngày mỗi lần hỏi.", "Chat supports up to $MAX_PERIOD_DAYS days per query.")
            } else {
                hits.add(
                    PeriodHit(m.range, QueryPeriod(today.minusDays(days - 1), today, locale.tr("$days ngày qua", "past $days days"), QueryPeriodKind.ROLLING))
                )
            }
        }
        Rx.ascii("""(?<!\d)(\d{1,3})\s*ngày\s*(?:qua|gần nhất|gần đây|vừa qua|vừa rồi|trở lại đây)""").findAll(n).forEach {
            handleRollingDays(it, it.groupValues[1].toLong())
        }
        Rx.ascii("""(?:past|last)\s+(\d{1,3})\s+days?""").findAll(n).forEach {
            handleRollingDays(it, it.groupValues[1].toLong())
        }

        fun dateHit(range: IntRange, y: Int?, m: Int, d: Int) {
            val year = y ?: today.year
            val date = try {
                LocalDate.of(year, m, d)
            } catch (_: Exception) {
                error = locale.tr("Ngày không hợp lệ: $d/$m. Hãy hỏi lại theo dạng dd/MM.", "Invalid date: $d/$m. Use dd/MM.")
                return
            }
            hits.add(PeriodHit(range, QueryPeriod(date, date, locale.tr("ngày ${QueryPeriod.fmt(date)}", AppTimeFormat.shortMonthDay(date, locale)), QueryPeriodKind.DATE)))
        }
        Rx.ascii("""(\d{4})-(\d{2})-(\d{2})""").findAll(n).forEach {
            dateHit(it.range, it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt())
        }
        Rx.ascii("""(?<![\d/])(\d{1,2})\s*/\s*(\d{1,2})(?:\s*/\s*(\d{4}))?(?![\d/])""").findAll(n).forEach {
            dateHit(it.range, it.groupValues[3].toIntOrNull(), it.groupValues[2].toInt(), it.groupValues[1].toInt())
        }
        Rx.ascii("""ngày (\d{1,2}) tháng (\d{1,2})""").findAll(n).forEach {
            dateHit(it.range, null, it.groupValues[2].toInt(), it.groupValues[1].toInt())
        }

        // Loại các kết quả chồng lấn, giữ theo thứ tự xuất hiện.
        val ordered = hits.sortedBy { it.range.first }
        val kept = mutableListOf<PeriodHit>()
        for (h in ordered) {
            if (kept.none { it.range.first <= h.range.last && h.range.first <= it.range.last }) kept.add(h)
        }
        if (error == null) {
            kept.firstOrNull { it.period.dayCount > MAX_PERIOD_DAYS }?.let {
                error = locale.tr("Chat hỗ trợ tối đa $MAX_PERIOD_DAYS ngày mỗi lần hỏi.", "Chat supports up to $MAX_PERIOD_DAYS days per query.")
            }
        }
        return PeriodScan(kept, error)
    }
}
