package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.ConfirmationState
import com.timewallet.mvp.domain.model.Goal
import com.timewallet.mvp.domain.model.GoalGroupState
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.GoalVersionStatus
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.OverlapResolution
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.model.TimeCategory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * v1.1.0 (D) — AI Time Coach: ỨNG DỤNG tính số, AI kể chuyện.
 *
 * [CoachDigestBuilder] dựng khối dữ liệu xác định từ sổ cái + Tag + mục tiêu. Mọi con số mà AI được phép nhắc nằm trong
 * [CoachDigest.allowedMinutes] / [CoachDigest.allowedCounts] / [CoachDigest.allowedDates]; [CoachGuard] bác bỏ câu chuyện có số ngoài tập đó,
 * khẳng định đã ghi/lưu/đổi dữ liệu, phán xét, suy diễn nhân quả hoặc khẳng định "không làm" chỉ vì chưa có bản ghi.
 * [CoachDigest.facts] là phần số liệu do ứng dụng tự viết: luôn hiển thị, kể cả khi AI lỗi hoặc bị guard bác.
 */
data class CoachDigest(
    val text: String,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val totalDays: Int,
    val daysWithData: Int,
    val allowedMinutes: Set<Int>,
    val allowedCounts: Set<Int>,
    val allowedDates: Set<String>,
    /** Câu số liệu trung lập do ứng dụng viết (không qua AI). */
    val facts: List<String>,
    val hasAnyData: Boolean,
    val hasPlanOrStateHistory: Boolean = false
)

object CoachDigestBuilder {
    private val dm = DateTimeFormatter.ofPattern("dd/MM")
    private val enMonthDay = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    const val MAX_TAG_LINES = 12
    const val MAX_GOAL_LINES = 8

    private fun mins(seconds: Long): Int = ((seconds + 30L) / 60L).toInt()

    /** @param days 1 = hôm nay; 7 = 7 ngày gần nhất (gồm hôm nay). */
    fun build(
        records: List<LedgerRecord>,
        tags: List<Tag>,
        goals: List<Goal>,
        days: Int,
        nowEpochMs: Long,
        zone: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): CoachDigest {
        val n = days.coerceIn(1, 31)
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate()
        val from = today.minusDays((n - 1).toLong())
        val todayStr = today.toString()
        val tagById = tags.associateBy { it.id }
        val activeTags = tags.filter { !it.isArchived }
        val hasUserTags = activeTags.isNotEmpty()
        val tagRelevantCategories = LedgerAnalyticsCalculator.resolveTagRelevantCategories(tags, goals)
        val dateFmt = if (locale == AppLocale.EN) enMonthDay else dm

        // 1) Gom thời gian đã diễn ra theo (ngày, đối tượng), phân tách trạng thái xác nhận, kế hoạch, gián đoạn, nghỉ/song song.
        data class Key(val date: LocalDate, val label: String, val category: TimeCategory)
        val perKey = HashMap<Key, Long>()
        val dataDays = HashSet<LocalDate>()
        var untaggedSeconds = 0L
        val untaggedByCategory = HashMap<TimeCategory, Long>()
        var confirmedOnlyTotalSeconds = 0L
        var doingTotalSeconds = 0L
        var parallelDayOverlapSeconds = 0L

        val plannedItems = ArrayList<String>()
        val pendingConfirmItems = ArrayList<String>()
        val reconcileItems = ArrayList<String>()
        val cancelledItems = ArrayList<String>()
        val adjustedOrInterruptedItems = ArrayList<String>()
        val breakItems = ArrayList<String>()
        val extraAllowedMinutes = HashSet<Int>()
        val extraAllowedCounts = HashSet<Int>()

        val fromStartMs = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val todayEndMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val unitMin = locale.tr("phút", "min")

        for (r in records) {
            val d = runCatching { LocalDate.parse(r.date) }.getOrNull() ?: continue
            val touchesRange = (!d.isBefore(from) && !d.isAfter(today)) ||
                (r.startedAt != null && r.endedAt != null && r.endedAt > fromStartMs && r.startedAt < todayEndMs)
            if (!touchesRange) continue
            val inOwnDay = !d.isBefore(from) && !d.isAfter(today)
            val tag = r.tagId?.let { tagById[it] }
            val objLabel = tag?.name ?: r.title
            val catName = r.category.localizedName(locale)
            val dayLabel = d.format(dateFmt)
            val conf = r.resolveConfirmationStateAt(nowEpochMs, todayStr)
            val plannedMin = mins(r.plannedDurationSeconds ?: r.durationSeconds)

            if (r.isNeedsReconciliation) {
                if (!inOwnDay) continue
                val m = mins(r.durationSeconds); extraAllowedMinutes += m
                val kindTxt = if (r.overlapResolution == OverlapResolution.BREAK_REJECTED) {
                    locale.tr("cần làm rõ (không phải nghỉ)", "needs clarification (not a break)")
                } else {
                    locale.tr("chờ đối soát chồng lấn", "awaiting overlap review")
                }
                reconcileItems += locale.tr(
                    "- $objLabel ($catName, $dayLabel): $m phút [$kindTxt — CHƯA TÍNH VÀO THỰC TẾ]",
                    "- $objLabel ($catName, $dayLabel): $m min [$kindTxt — NOT COUNTED AS ACTUAL]"
                )
                continue
            }

            when (conf) {
                ConfirmationState.CANCELLED -> {
                    if (!inOwnDay) continue
                    extraAllowedMinutes += plannedMin
                    cancelledItems += locale.tr(
                        "- $objLabel ($catName, $dayLabel): dự kiến $plannedMin phút [ĐÃ HỦY / KHÔNG DIỄN RA]",
                        "- $objLabel ($catName, $dayLabel): planned $plannedMin min [CANCELLED / DID NOT HAPPEN]"
                    )
                    continue
                }
                ConfirmationState.PLANNED -> {
                    if (!inOwnDay) continue
                    extraAllowedMinutes += plannedMin
                    plannedItems += locale.tr(
                        "- $objLabel ($catName, $dayLabel): $plannedMin phút [KẾ HOẠCH DỰ KIẾN — chưa thực hiện]",
                        "- $objLabel ($catName, $dayLabel): $plannedMin min [PLANNED — not executed yet]"
                    )
                    continue
                }
                ConfirmationState.PENDING_CONFIRMATION -> {
                    val displayDay = if (inOwnDay) d else Instant.ofEpochMilli(r.endedAt ?: fromStartMs).atZone(zone).toLocalDate()
                    if (!displayDay.isBefore(from) && !displayDay.isAfter(today)) {
                        val elapsedM = mins(r.actualElapsedSecondsAt(nowEpochMs, todayStr))
                        extraAllowedMinutes += elapsedM; extraAllowedMinutes += plannedMin
                        val dispLbl = displayDay.format(dateFmt)
                        pendingConfirmItems += locale.tr(
                            "- $objLabel ($catName, $dispLbl): dự kiến $plannedMin phút (đã qua phần khai báo $elapsedM phút) [CHỜ XÁC NHẬN — CHƯA TÍNH HOÀN THÀNH]",
                            "- $objLabel ($catName, $dispLbl): planned $plannedMin min (elapsed $elapsedM min) [AWAITING CONFIRMATION — NOT MARKED DONE]"
                        )
                    }
                    continue
                }
                ConfirmationState.ADJUSTED -> if (inOwnDay) {
                    val actualM = mins(r.durationSeconds)
                    extraAllowedMinutes += actualM; extraAllowedMinutes += plannedMin
                    adjustedOrInterruptedItems += locale.tr(
                        "- $objLabel ($dayLabel): kế hoạch $plannedMin phút -> điều chỉnh thực tế $actualM phút [ĐÃ ĐIỀU CHỈNH]",
                        "- $objLabel ($dayLabel): planned $plannedMin min -> adjusted actual $actualM min [ADJUSTED]"
                    )
                }
                ConfirmationState.INTERRUPTED -> if (inOwnDay) {
                    val actualM = mins(r.durationSeconds)
                    extraAllowedMinutes += actualM; extraAllowedMinutes += plannedMin
                    adjustedOrInterruptedItems += locale.tr(
                        "- $objLabel ($dayLabel): kế hoạch $plannedMin phút -> gián đoạn/dừng sớm ở $actualM phút [GIÁN ĐOẠN]",
                        "- $objLabel ($dayLabel): planned $plannedMin min -> ended early at $actualM min [INTERRUPTED]"
                    )
                }
                else -> Unit
            }

            if (r.overlapResolution == OverlapResolution.BREAK_CONFIRMED && r.category != TimeCategory.WORK && inOwnDay) {
                val bm = mins(r.durationSeconds); extraAllowedMinutes += bm
                breakItems += locale.tr(
                    "- $objLabel ($catName, $dayLabel): $bm phút [KHOẢNG NGHỈ XEN GIỮA CÓ CHỦ ĐÍCH]",
                    "- $objLabel ($catName, $dayLabel): $bm min [INTENTIONAL BREAK]"
                )
            }

            val label = tag?.name ?: if (r.category in tagRelevantCategories) {
                locale.tr("(chưa gắn Tag) ", "(untagged) ") + catName
            } else {
                r.title.takeIf { it.isNotBlank() } ?: catName
            }
            var sliceDay = from
            while (!sliceDay.isAfter(today)) {
                val daySec = LedgerAnalyticsCalculator.recordActualSecondsInDateRange(
                    record = r,
                    from = sliceDay,
                    to = sliceDay,
                    nowEpochMs = nowEpochMs,
                    zoneId = zone,
                    confirmedFinalOnly = false
                )
                if (daySec > 0L) {
                    if (conf.isConfirmedFinalActual) confirmedOnlyTotalSeconds += daySec
                    else if (conf == ConfirmationState.DOING) doingTotalSeconds += daySec
                    dataDays += sliceDay
                    if (tag == null && r.category in tagRelevantCategories) {
                        untaggedSeconds += daySec
                        untaggedByCategory[r.category] = (untaggedByCategory[r.category] ?: 0L) + daySec
                    }
                    val k = Key(sliceDay, label, r.category)
                    perKey[k] = (perKey[k] ?: 0L) + daySec
                }
                sliceDay = sliceDay.plusDays(1)
            }
        }

        // Tính tổng chồng lấn song song theo từng ngày trong kỳ (không cộng trùng quỹ ngày).
        var curDay = from
        var dedupTimedSecondsPeriod = 0L
        val timedByDay = LinkedHashMap<LocalDate, Long>()
        while (!curDay.isAfter(today)) {
            val st = LedgerAnalyticsCalculator.computeDayStats(curDay.toString(), records, zone, nowEpochMs)
            dedupTimedSecondsPeriod += st.timedSeconds
            parallelDayOverlapSeconds += st.parallelOverlapSeconds
            timedByDay[curDay] = st.timedSeconds
            curDay = curDay.plusDays(1)
        }

        val allowedMinutes = HashSet<Int>(extraAllowedMinutes)
        val allowedCounts = HashSet<Int>(extraAllowedCounts)
        val allowedDates = HashSet<String>()
        allowedCounts += n
        allowedCounts += dataDays.size
        allowedCounts += (n - dataDays.size).coerceAtLeast(0)
        allowedCounts += plannedItems.size
        allowedCounts += pendingConfirmItems.size
        allowedCounts += reconcileItems.size
        allowedCounts += cancelledItems.size
        if (confirmedOnlyTotalSeconds > 0L) allowedMinutes += mins(confirmedOnlyTotalSeconds)
        if (doingTotalSeconds > 0L) allowedMinutes += mins(doingTotalSeconds)
        if (parallelDayOverlapSeconds > 0L) {
            allowedMinutes += mins(parallelDayOverlapSeconds)
            allowedMinutes += mins(dedupTimedSecondsPeriod)
        }
        var d0 = from
        while (!d0.isAfter(today)) {
            allowedDates += d0.format(dm)
            allowedDates += "%02d/%02d".format(d0.monthValue, d0.dayOfMonth)
            allowedDates += d0.format(enMonthDay)
            d0 = d0.plusDays(1)
        }

        val facts = ArrayList<String>()
        val sb = StringBuilder()
        sb.append(
            locale.tr(
                "[DỮ LIỆU ĐÃ ĐƯỢC ỨNG DỤNG TÍNH — chỉ được nhắc các con số có trong khối này]\n",
                "[APP-VERIFIED DATA — only cite numbers present in this block]\n"
            )
        )
        sb.append(
            locale.tr(
                "Kỳ: ${from.format(dateFmt)} → ${today.format(dateFmt)} ($n ngày); có dữ liệu ${dataDays.size}/$n ngày. Hôm nay là ${today.format(dateFmt)}.\n",
                "Period: ${from.format(dateFmt)} → ${today.format(dateFmt)} ($n days); logged ${dataDays.size}/$n days. Today is ${today.format(dateFmt)}.\n"
            )
        )
        val coverage = when {
            dataDays.isEmpty() -> locale.tr("Chưa có bản ghi nào trong kỳ này.", "No records logged in this period yet.")
            dataDays.size < 3 -> locale.tr("Dữ liệu còn mỏng (dưới 3 ngày có ghi nhận): nhận xét cần thận trọng.", "Sparse data (fewer than 3 logged days): keep takeaways tentative.")
            dataDays.size < n -> locale.tr("Có ngày chưa ghi nhận: nhận xét chỉ dựa trên các ngày đã có dữ liệu.", "Some days are unlogged: conclusions reflect logged days only.")
            else -> locale.tr("Mọi ngày trong kỳ đều có ghi nhận.", "Every day in this period has logged activity.")
        }
        sb.append(locale.tr("Độ đầy đủ: $coverage\n", "Coverage: $coverage\n"))
        if (hasUserTags && untaggedSeconds > 0 && untaggedByCategory.isNotEmpty()) {
            val parts = untaggedByCategory.entries
                .sortedByDescending { it.value }
                .take(3)
                .map { (cat, sec) ->
                    val m = mins(sec); allowedMinutes += m
                    "${cat.localizedName(locale)}: $m $unitMin"
                }
            val totalM = mins(untaggedSeconds); allowedMinutes += totalM
            sb.append(
                locale.tr(
                    "Thời gian chưa gắn Tag (chỉ xét danh mục có Tag/Mục tiêu Tag): ${parts.joinToString(", ")} (tổng $totalM phút).\n",
                    "Untagged time (tag-tracked categories only): ${parts.joinToString(", ")} (total $totalM min).\n"
                )
            )
        } else if (!hasUserTags) {
            sb.append(
                locale.tr(
                    "Người dùng chưa tạo Tag cá nhân nào: nhận xét dựa theo hoạt động và danh mục, không nhắc thiếu Tag.\n",
                    "No custom Tags exist yet: summarize by activity/category without mentioning missing tags.\n"
                )
            )
        } else {
            sb.append(
                locale.tr(
                    "Các danh mục có Tag đang được gắn đầy đủ; không nhắc thiếu Tag ở các danh mục chưa dùng Tag (như Ngủ/nghỉ).\n",
                    "Tag-tracked categories are tagged cleanly; do not flag untagged time in untagged categories like Sleep/Rest.\n"
                )
            )
        }

        // 2) Mục tiêu đang áp dụng + phát hiện đánh đổi giữa mục tiêu MAX vượt hạn mức & MIN đang thiếu.
        val groups = goals.groupBy { it.groupId }
        val goalLines = ArrayList<String>()
        val unmetMinGoalNames = ArrayList<String>()
        val overMaxGoalNames = ArrayList<String>()
        for ((_, versions) in groups) {
            if (GoalRules.groupState(versions) != GoalGroupState.ACTIVE) continue
            val open = GoalRules.latest(versions) ?: continue
            if (open.status != GoalVersionStatus.ACTIVE) continue
            val name = GoalRules.displayName(open, { id -> tagById[id]?.name }, locale)
            val kindTxt = if (open.kind == GoalKind.MIN) locale.tr("tối thiểu", "at least") else locale.tr("tối đa", "at most")
            val perTxt = if (open.period == GoalPeriod.DAY) locale.tr("ngày", "day") else locale.tr("tuần", "week")
            val tgtMin = mins(open.targetSeconds); allowedMinutes += tgtMin
            val line = StringBuilder("- $name: $kindTxt $tgtMin $unitMin/$perTxt.")
            if (open.period == GoalPeriod.DAY) {
                val series = GoalRules.dailySeries(versions, records, from, today, nowEpochMs, zone)
                if (series.isNotEmpty()) {
                    val met = series.count { it.met }
                    allowedCounts += met; allowedCounts += series.size
                    line.append(locale.tr(" Theo ngày ($unitMin): ", " Daily ($unitMin): "))
                    line.append(series.joinToString("; ") { p ->
                        val m = mins(p.usedSeconds); allowedMinutes += m
                        allowedDates += p.date.format(dm); allowedDates += p.date.format(enMonthDay)
                        "${p.date.format(dateFmt)}=$m"
                    })
                    line.append(". ")
                    line.append(
                        if (open.kind == GoalKind.MIN) {
                            locale.tr("Đạt $met/${series.size} ngày.", "Met $met/${series.size} days.")
                        } else {
                            locale.tr("Trong giới hạn $met/${series.size} ngày.", "Within cap $met/${series.size} days.")
                        }
                    )
                }
                val used = GoalRules.progress(open, records, today, nowEpochMs, zone)
                val confSec = GoalRules.confirmedUsedSeconds(open.targetType, open.targetKey, records, today, today, nowEpochMs, zone)
                val u = mins(used.usedSeconds); val rem = (tgtMin - u).coerceAtLeast(0); val over = (u - tgtMin).coerceAtLeast(0); val cu = mins(confSec)
                val minMetConfirmed = confSec >= open.targetSeconds
                allowedMinutes += u; allowedMinutes += rem; allowedMinutes += over; allowedMinutes += cu
                if (open.kind == GoalKind.MIN && !minMetConfirmed) unmetMinGoalNames += name
                if (open.kind == GoalKind.MAX && !used.met) overMaxGoalNames += "$name (+${TimeRange.formatDuration(over, locale)})"
                line.append(locale.tr(" Hôm nay: $u phút", " Today: $u min"))
                if (cu != u) line.append(locale.tr(" (đã chốt xác nhận: $cu phút)", " (confirmed: $cu min)"))
                if (open.kind == GoalKind.MIN) {
                    line.append(if (minMetConfirmed) locale.tr("; đã đạt.", "; target met.") else locale.tr("; còn thiếu $rem phút.", "; $rem min short."))
                } else {
                    line.append(if (used.met) locale.tr("; còn trong giới hạn (còn $rem phút).", "; within cap ($rem min left).") else locale.tr("; vượt giới hạn $over phút.", "; over cap by $over min."))
                }
                val uFmt = TimeRange.formatDuration(u, locale)
                val tFmt = TimeRange.formatDuration(tgtMin, locale)
                val cuFmt = TimeRange.formatDuration(cu, locale)
                val overFmt = TimeRange.formatDuration(over, locale)
                facts += if (open.kind == GoalKind.MIN) {
                    when {
                        minMetConfirmed -> locale.tr("$name hôm nay: $uFmt — đã đạt mục tiêu tối thiểu $tFmt.", "$name today: $uFmt — met minimum goal ($tFmt).")
                        u == 0 -> locale.tr("$name hôm nay: chưa ghi nhận — mục tiêu tối thiểu $tFmt.", "$name today: nothing logged — minimum goal $tFmt.")
                        else -> locale.tr("$name hôm nay: $uFmt / $tFmt (đã xác nhận $cuFmt) — chưa chốt đạt mục tiêu.", "$name today: $uFmt / $tFmt (confirmed $cuFmt) — not confirmed as met.")
                    }
                } else {
                    if (used.met) locale.tr("$name hôm nay: $uFmt / giới hạn $tFmt — còn trong giới hạn.", "$name today: $uFmt / $tFmt cap — under cap.")
                    else locale.tr("$name hôm nay: $uFmt / giới hạn $tFmt — vượt $overFmt.", "$name today: $uFmt / $tFmt cap — over by $overFmt.")
                }
            } else {
                val used = GoalRules.progress(open, records, today, nowEpochMs, zone)
                val (pStart, pEnd) = GoalRules.periodBounds(GoalPeriod.WEEK, today)
                val confSec = GoalRules.confirmedUsedSeconds(open.targetType, open.targetKey, records, pStart, pEnd, nowEpochMs, zone)
                val u = mins(used.usedSeconds); val rem = (tgtMin - u).coerceAtLeast(0); val over = (u - tgtMin).coerceAtLeast(0); val cu = mins(confSec)
                val minMetConfirmed = confSec >= open.targetSeconds
                allowedMinutes += u; allowedMinutes += rem; allowedMinutes += over; allowedMinutes += cu
                if (open.kind == GoalKind.MIN && !minMetConfirmed) unmetMinGoalNames += name
                if (open.kind == GoalKind.MAX && !used.met) overMaxGoalNames += "$name (+${TimeRange.formatDuration(over, locale)})"
                val psD = LocalDate.parse(used.periodStart)
                val peD = LocalDate.parse(used.periodEnd)
                allowedDates += psD.format(dm); allowedDates += peD.format(dm)
                allowedDates += psD.format(enMonthDay); allowedDates += peD.format(enMonthDay)
                val psLbl = psD.format(dateFmt); val peLbl = peD.format(dateFmt)
                line.append(locale.tr(" Tuần này ($psLbl–$peLbl) đến hiện tại: $u phút", " This week ($psLbl–$peLbl) so far: $u min"))
                if (cu != u) line.append(locale.tr(" (đã chốt xác nhận: $cu phút)", " (confirmed: $cu min)"))
                line.append(
                    if (open.kind == GoalKind.MIN) {
                        if (minMetConfirmed) locale.tr("; đã đạt.", "; target met.") else locale.tr("; còn thiếu $rem phút.", "; $rem min short.")
                    } else {
                        if (used.met) locale.tr("; còn trong giới hạn (còn $rem phút).", "; under cap ($rem min left).") else locale.tr("; vượt giới hạn $over phút.", "; over cap by $over min.")
                    }
                )
                val uFmt = TimeRange.formatDuration(u, locale)
                val tFmt = TimeRange.formatDuration(tgtMin, locale)
                val overFmt = TimeRange.formatDuration(over, locale)
                facts += if (open.kind == GoalKind.MIN) {
                    locale.tr(
                        "$name tuần này: $uFmt / $tFmt" + if (minMetConfirmed) " — đã đạt." else " — chưa đạt mục tiêu xác nhận.",
                        "$name this week: $uFmt / $tFmt" + if (minMetConfirmed) " — target met." else " — confirmed goal not yet met."
                    )
                } else {
                    locale.tr(
                        "$name tuần này: $uFmt / giới hạn $tFmt" + if (used.met) " — còn trong giới hạn." else " — vượt $overFmt.",
                        "$name this week: $uFmt / $tFmt cap" + if (used.met) " — under cap." else " — over by $overFmt."
                    )
                }
            }
            goalLines += line.toString()
        }
        if (goalLines.isEmpty()) {
            sb.append(locale.tr("Mục tiêu: người dùng chưa đặt mục tiêu nào.\n", "Goals: user has no active goals configured.\n"))
        } else {
            sb.append(locale.tr("Mục tiêu đang áp dụng:\n", "Active goals:\n"))
            goalLines.take(MAX_GOAL_LINES).forEach { sb.append(it).append('\n') }
        }

        // 2b) Mâu thuẫn / đánh đổi & xu hướng có thật trong kỳ
        val observationNotes = ArrayList<String>()
        if (overMaxGoalNames.isNotEmpty() && unmetMinGoalNames.isNotEmpty()) {
            observationNotes += locale.tr(
                "Đánh đổi mục tiêu: ${overMaxGoalNames.first()} đã vượt giới hạn trong khi mục tiêu tối thiểu \"${unmetMinGoalNames.first()}\" chưa đạt.",
                "Goal trade-off: ${overMaxGoalNames.first()} exceeded its cap while minimum goal \"${unmetMinGoalNames.first()}\" is still behind."
            )
        }
        val planAcc = TaskHabitEngine.computePlanVsActualDelta(records, locale)
        if (planAcc.sampleCount >= 2 && planAcc.summaryText.isNotBlank()) {
            if (!planAcc.usedMinutesDisplayOnly) allowedCounts += kotlin.math.abs(planAcc.avgDeltaPercent)
            allowedMinutes += planAcc.plannedMinutesTotal.toInt()
            allowedMinutes += planAcc.actualMinutesTotal.toInt()
            allowedMinutes += kotlin.math.abs(planAcc.deltaMinutesTotal).toInt()
            allowedCounts += planAcc.sampleCount
            observationNotes += planAcc.summaryText
        }
        if (n >= 4 && dataDays.size >= 2) {
            val midIdx = n / 2
            val firstHalfDays = (0 until midIdx).map { from.plusDays(it.toLong()) }
            val secondHalfDays = (midIdx until n).map { from.plusDays(it.toLong()) }
            val firstAvgMin = firstHalfDays.mapNotNull { d -> timedByDay[d]?.takeIf { it > 0L } }.average().let { if (it.isNaN()) 0 else mins(it.toLong()) }
            val secondAvgMin = secondHalfDays.mapNotNull { d -> timedByDay[d]?.takeIf { it > 0L } }.average().let { if (it.isNaN()) 0 else mins(it.toLong()) }
            if (firstAvgMin > 0 && secondAvgMin > 0) {
                allowedMinutes += firstAvgMin; allowedMinutes += secondAvgMin
                val diffMin = kotlin.math.abs(secondAvgMin - firstAvgMin)
                if (diffMin >= 30) {
                    allowedMinutes += diffMin
                    val dir = if (secondAvgMin > firstAvgMin) locale.tr("tăng", "rose") else locale.tr("giảm", "dipped")
                    observationNotes += locale.tr(
                        "Nhịp ghi nhận có mốc giờ nửa sau kỳ $dir từ trung bình ${TimeRange.formatDuration(firstAvgMin, locale)}/ngày lên ${TimeRange.formatDuration(secondAvgMin, locale)}/ngày.",
                        "Average daily timed logs $dir from ${TimeRange.formatDuration(firstAvgMin, locale)}/day in the first half to ${TimeRange.formatDuration(secondAvgMin, locale)}/day later in the period."
                    )
                }
            }
        }
        if (observationNotes.isNotEmpty()) {
            sb.append(locale.tr("Quan sát xu hướng & rủi ro:\n", "Observed trends & risks:\n"))
            observationNotes.forEach { sb.append("- ").append(it).append('\n') }
        }

        // 3) Hoạt động theo Tag/nhãn trong kỳ và hôm nay.
        val totals = perKey.entries.groupBy { it.key.label }.mapValues { (_, es) -> es.sumOf { it.value } to es.first().key.category }
        if (totals.isEmpty()) {
            sb.append(locale.tr("Hoạt động trong kỳ: chưa có.\n", "Activities in period: none logged.\n"))
        } else {
            val header = when {
                hasUserTags && locale == AppLocale.VI -> "Hoạt động trong kỳ (phút, theo Tag; danh mục trong ngoặc):\n"
                hasUserTags -> "Activities in period (min, by Tag; category in parentheses):\n"
                locale == AppLocale.VI -> "Hoạt động trong kỳ (phút, theo hoạt động; danh mục trong ngoặc):\n"
                else -> "Activities in period (min, by activity; category in parentheses):\n"
            }
            sb.append(header)
            totals.entries.sortedByDescending { it.value.first }.take(MAX_TAG_LINES).forEach { (label, v) ->
                val m = mins(v.first); allowedMinutes += m
                sb.append("- $label (${v.second.localizedName(locale)}): $m\n")
            }
        }
        if (n > 1 && totals.isNotEmpty()) {
            sb.append(
                locale.tr(
                    "Theo ngày (phút; chỉ các ngày có ghi nhận):\n",
                    "Daily breakdown (min; logged days only):\n"
                )
            )
            totals.entries.sortedByDescending { it.value.first }.take(MAX_TAG_LINES).forEach { (label, _) ->
                val perDay = perKey.entries.filter { it.key.label == label }.sortedBy { it.key.date }
                sb.append("- $label: ").append(perDay.joinToString("; ") { e ->
                    val m = mins(e.value); allowedMinutes += m; "${e.key.date.format(dateFmt)}=$m"
                }).append('\n')
            }
        }
        val todayTotals = perKey.entries.filter { it.key.date == today }.groupBy { it.key.label }.mapValues { (_, es) -> es.sumOf { it.value } to es.first().key.category }
        if (n > 1 && todayTotals.isNotEmpty()) {
            sb.append(locale.tr("Hôm nay (phút): ", "Today (min): "))
            sb.append(todayTotals.entries.sortedByDescending { it.value.first }.take(MAX_TAG_LINES).joinToString("; ") { (label, v) ->
                val m = mins(v.first); allowedMinutes += m; "$label=$m"
            }).append('\n')
        }
        if (parallelDayOverlapSeconds > 0L) {
            val dedupMin = mins(dedupTimedSecondsPeriod)
            val overlapMin = mins(parallelDayOverlapSeconds)
            allowedMinutes += dedupMin; allowedMinutes += overlapMin
            sb.append(
                locale.tr(
                    "Hoạt động song song: tổng quỹ thực tế đã khử trùng là $dedupMin phút (phần chạy song song $overlapMin phút không cộng trùng vào quỹ ngày).\n",
                    "Overlapping sessions: deduplicated daily total is $dedupMin min ($overlapMin min overlapped, never double-counted).\n"
                )
            )
            facts += locale.tr(
                "Thời gian song song trong kỳ: ${TimeRange.formatDuration(overlapMin, locale)} (tổng quỹ ngày thực tế không cộng trùng).",
                "Parallel overlap in period: ${TimeRange.formatDuration(overlapMin, locale)} (daily total stays deduplicated)."
            )
        }
        if (adjustedOrInterruptedItems.isNotEmpty()) {
            sb.append(locale.tr("Điều chỉnh / Gián đoạn so với kế hoạch:\n", "Adjusted / interrupted vs. plan:\n"))
            adjustedOrInterruptedItems.take(8).forEach { sb.append(it).append('\n') }
        }
        if (breakItems.isNotEmpty()) {
            sb.append(locale.tr("Khoảng nghỉ xen giữa đã xác nhận:\n", "Confirmed breaks:\n"))
            breakItems.take(8).forEach { sb.append(it).append('\n') }
        }
        if (pendingConfirmItems.isNotEmpty()) {
            sb.append(
                locale.tr(
                    "Chờ xác nhận (CHƯA TÍNH HOÀN THÀNH — tuyệt đối không xem là đã xảy ra xong):\n",
                    "Awaiting confirmation (NOT COUNTED DONE — never treat as finished):\n"
                )
            )
            pendingConfirmItems.take(8).forEach { sb.append(it).append('\n') }
            facts += locale.tr(
                "Có ${pendingConfirmItems.size} hoạt động đang chờ xác nhận kết thúc (chưa tính hoàn thành).",
                "${pendingConfirmItems.size} activity block(s) await completion confirmation (excluded from finished totals)."
            )
        }
        if (reconcileItems.isNotEmpty()) {
            sb.append(
                locale.tr(
                    "Cần đối soát chồng lấn (CHƯA XÁC NHẬN — không tính vào kết quả thực tế):\n",
                    "Overlap reconciliation pending (UNCONFIRMED — excluded from actuals):\n"
                )
            )
            reconcileItems.take(8).forEach { sb.append(it).append('\n') }
            facts += locale.tr(
                "Có ${reconcileItems.size} mục chồng lấn cần đối soát (chưa tính vào thực tế).",
                "${reconcileItems.size} overlap item(s) need reconciliation (excluded from actuals)."
            )
        }
        if (plannedItems.isNotEmpty()) {
            sb.append(locale.tr("Kế hoạch dự kiến (chưa bắt đầu):\n", "Upcoming planned blocks (not started):\n"))
            plannedItems.take(8).forEach { sb.append(it).append('\n') }
        }
        if (cancelledItems.isNotEmpty()) {
            sb.append(locale.tr("Kế hoạch đã hủy (không diễn ra):\n", "Cancelled plans (did not happen):\n"))
            cancelledItems.take(8).forEach { sb.append(it).append('\n') }
        }

        if (todayTotals.isNotEmpty()) {
            val todayListStr = todayTotals.entries.sortedByDescending { it.value.first }.take(6)
                .joinToString(", ") { (label, v) -> "$label ${TimeRange.formatDuration(mins(v.first), locale)}" }
            facts += locale.tr("Hôm nay đã ghi nhận: $todayListStr.", "Logged today: $todayListStr.")
        }
        if (n > 1) {
            facts += locale.tr(
                "Có dữ liệu ${dataDays.size}/$n ngày trong kỳ ${from.format(dateFmt)}–${today.format(dateFmt)}.",
                "Logged data on ${dataDays.size}/$n days (${from.format(dateFmt)}–${today.format(dateFmt)})."
            )
        }
        if (hasUserTags && untaggedSeconds > 0L) {
            val compactUntagged = AppTimeFormat.compactDuration(untaggedSeconds, locale)
            facts += locale.tr(
                "Chưa gắn Tag (chỉ xét danh mục đang dùng Tag): $compactUntagged.",
                "Untagged in tag-tracked categories: $compactUntagged."
            )
        }
        val hasPlanHistory = plannedItems.isNotEmpty() || pendingConfirmItems.isNotEmpty() || reconcileItems.isNotEmpty() || cancelledItems.isNotEmpty()
        if (dataDays.isEmpty()) {
            facts += locale.tr(
                "Chưa có bản ghi thực tế nào trong kỳ để phân tích.",
                "No actual records logged in this period yet."
            )
        }
        return CoachDigest(
            text = sb.toString().trimEnd(),
            fromDate = from, toDate = today, totalDays = n, daysWithData = dataDays.size,
            allowedMinutes = allowedMinutes, allowedCounts = allowedCounts, allowedDates = allowedDates,
            facts = facts, hasAnyData = dataDays.isNotEmpty(), hasPlanOrStateHistory = hasPlanHistory
        )
    }
}

/** Kết quả kiểm tra lời kể của AI. */
sealed class CoachCheck {
    object Ok : CoachCheck()
    data class Rejected(val reason: String) : CoachCheck()
}

enum class CoachActionKind(val storageKey: String, val ctaLabelVi: String) {
    PLAN("PLAN", "Lên lịch"),
    REVIEW_SCHEDULE("REVIEW_SCHEDULE", "Rà lịch"),
    TIMER("TIMER", "Bấm giờ"),
    TAG("TAG", "Gắn Tag"),
    REFLECT("REFLECT", "Nhìn lại");

    fun localizedCta(locale: AppLocale = AppLocale.VI): String = when (this) {
        PLAN -> locale.tr("Lên lịch", "Schedule")
        REVIEW_SCHEDULE -> locale.tr("Rà lịch", "Review")
        TIMER -> locale.tr("Bấm giờ", "Start timer")
        TAG -> locale.tr("Gắn Tag", "Tag")
        REFLECT -> locale.tr("Nhìn lại", "Reflect")
    }
}

/** Việc gợi ý tiếp theo để người dùng tự quyết (chỉ mở form/màn hình phù hợp, KHÔNG tự ghi DB). */
data class CoachActionItem(
    val title: String,
    val kind: CoachActionKind = CoachActionKind.PLAN,
    val targetCategoryKey: String? = null,
    val targetTagId: String? = null,
    val targetLabel: String? = null,
    val durationMinutes: Int? = null
)

/** Đầu ra Wally AI Coach dạng có cấu trúc, ngắn gọn và dễ quét mắt. */
data class CoachBrief(
    val headline: String,
    val highlights: List<String> = emptyList(),
    val watchout: String? = null,
    val actionItems: List<CoachActionItem> = emptyList()
)

sealed class CoachStructuredCheck {
    data class Ok(val story: String, val brief: CoachBrief) : CoachStructuredCheck()
    data class Rejected(val reason: String) : CoachStructuredCheck()
}

/** Đề xuất mục tiêu do AI gợi ý — chỉ là THẺ ĐỀ XUẤT chờ người dùng xác nhận, không bao giờ tự tạo. */
data class CoachSuggestion(
    val targetType: GoalTargetType,
    val targetKey: String,
    val targetLabel: String,
    val kind: GoalKind,
    val period: GoalPeriod,
    val targetSeconds: Long
)

object CoachGuard {
    const val MAX_STORY_CHARS = 900

    private val judgement = Rx.ascii(
        """(?<![a-z])(lang phi|vo ich|luoi|that bai|te hai|dang xau ho|khong nen choi|vo bo|sa doa|nghien|lazy|worthless|useless|wasted time|shameful|pathetic|addicted|terrible habit)(?![a-z])"""
    )
    private val causal = Rx.ascii(
        """(?<![a-z])(nguyen nhan|gay ra|dan den|chinh vi|la do |boi vi ban|ket qua cua viec|caused by|because you|as a result of|the reason you)(?![a-z])"""
    )
    // Đoán lý do/cảm xúc/ý định của người dùng (kể cả khi có "có vẻ"): dữ liệu thời gian không nói điều đó.
    private val motive = Rx.ascii(
        """(?<![a-z])(thu gian|giai tri cua ban|xa stress|giai toa|ban (dang )?(cam thay|met|ap luc|chan|buon|vui)|de nghi ngoi|sau nhung khoi|sau khi (tap trung|lam viec|hoc)|to unwind|to destress|stress relief|you feel (tired|stressed|bored|happy|sad)|trying to relax)(?![a-z])"""
    )
    private val negativeClaim = Rx.ascii(
        """(?<![a-z])(ban (da )?khong (he )?(chay|tap|doc|hoc|lam|danh|thuc hien|dung)|khong he (chay|tap|doc|hoc|lam|danh)|you (did not|didn't|never) (run|exercise|read|study|work|practice))(?![a-z])"""
    )
    private val falseGoalMetWithoutActual = Rx.ascii(
        """(?<![a-z])(da dat muc tieu|hoan thanh muc tieu|da hoan thanh du|achieved your goal|goal completed|met the target)(?![a-z])"""
    )

    // Coach KHÔNG dùng ReplyGuard.claimsStateChange: "đã ghi nhận 175 phút" là MÔ TẢ dữ liệu người dùng (hợp lệ); chỉ chặn việc chính Wally nói mình đã/sẽ làm thay đổi.
    // Dùng chữ có dấu (không bỏ dấu): "đặt" (đặt mục tiêu) khác "đạt" (đạt mục tiêu).
    private val ownChange = listOf(
        Rx.uni("""(?<![\p{L}])(mình|wally|tôi)\s+(đã|vừa|sẽ)\s+(ghi|lưu|tạo|đặt|cập nhật|xóa|sửa|thêm|thay đổi|điều chỉnh|hủy)(?![\p{L}])"""),
        Rx.uni("""(?<![\p{L}])(đã|vừa)\s+(tạo|đặt|lưu|cập nhật|xóa|sửa|thêm|thay đổi|điều chỉnh|hủy)\s+(cho bạn|giúp bạn|mục tiêu|bản ghi|dữ liệu|kế hoạch|nhắc nhở|vào sổ)"""),
        Rx.uni("""(?<![\p{L}])(đã ghi|đã lưu)\s+(vào|thêm|giúp|cho bạn)"""),
        Rx.uni("""không cần xác nhận|tự động (tạo|đặt|lưu|thêm|cập nhật|xóa|sửa)"""),
        Rx.uni("""(?<![\p{L}])(i|wally|we)\s+(already\s+)?(saved|logged|created|updated|deleted|modified|scheduled|changed|cancelled)\s+(it|that|this|your|the\s+(record|goal|plan|schedule|session))(?![\p{L}])"""),
        Rx.uni("""without\s+confirmation|automatically\s+(saved|logged|created|added|updated|deleted)""")
    )

    /** True nếu lời kể nói chính Wally đã/sẽ ghi, lưu, tạo, đặt, sửa, xóa dữ liệu hoặc mục tiêu. */
    fun claimsOwnChange(text: String): Boolean {
        val t = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC).lowercase()
        return ownChange.any { it.containsMatchIn(t) }
    }

    // "10–20 phút" / "10-20 min" ⇒ cả hai đầu đều là thời lượng: tách để mỗi số được đối chiếu với dữ liệu.
    private val durationRange = Rx.uni(
        """(\d+(?:[.,]\d+)?)\s*[-–]\s*(\d+(?:[.,]\d+)?)\s*(giờ|tiếng|phút|hours?|hrs?|minutes?|mins?|min|h(?![\p{L}])|p(?![\p{L}])|m(?![\p{L}]))""",
        RegexOption.IGNORE_CASE
    )

    // Hỗ trợ cả đơn vị VI (`giờ/tiếng/h/phút/p`) và EN (`hours/hrs/h/minutes/mins/min/m`).
    private val duration = Rx.uni(
        """(\d+(?:[.,]\d+)?)\s*(?:giờ|tiếng|hours?|hrs?|h(?![\p{L}]))(?:\s*(\d{1,2})\s*(?:phút|minutes?|mins?|min|p(?![\p{L}])|m(?![\p{L}]))?)?|(\d+)\s*(?:phút|minutes?|mins?|min|p(?![\p{L}])|m(?![\p{L}]))""",
        RegexOption.IGNORE_CASE
    )
    private val dateToken = Rx.uni("""\d{1,2}/\d{1,2}""")
    private val enMonthDayToken = Rx.uni("""\b(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+\d{1,2}\b""", RegexOption.IGNORE_CASE)
    private val anyNumber = Rx.uni("""\d+""")

    private fun fold(s: String): String = TagRules.nameKey(s)

    /** Số phút của một nhóm khớp [duration] (giờ[ phút] hoặc phút). */
    private fun minutesOf(m: MatchResult): Int {
        val g = m.groupValues
        if (g[3].isNotEmpty()) return g[3].toInt()
        val h = g[1].replace(',', '.').toDoubleOrNull() ?: return -1
        val extra = g[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
        return Math.round(h * 60).toInt() + extra
    }

    fun check(story: String?, digest: CoachDigest): CoachCheck {
        val text = story?.trim().orEmpty()
        if (text.isEmpty()) return CoachCheck.Rejected("Lời kể trống.")
        if (text.length > MAX_STORY_CHARS) return CoachCheck.Rejected("Lời kể quá dài.")
        if (claimsOwnChange(text)) return CoachCheck.Rejected("Khẳng định đã ghi/lưu/đổi dữ liệu.")
        val f = fold(text)
        if (judgement.containsMatchIn(f)) return CoachCheck.Rejected("Có lời phán xét.")
        if (causal.containsMatchIn(f)) return CoachCheck.Rejected("Khẳng định quan hệ nhân quả.")
        if (motive.containsMatchIn(f)) return CoachCheck.Rejected("Đoán lý do/cảm xúc của người dùng.")
        if (negativeClaim.containsMatchIn(f)) return CoachCheck.Rejected("Khẳng định người dùng không làm vì chưa có bản ghi.")
        if (!digest.hasAnyData && falseGoalMetWithoutActual.containsMatchIn(f)) {
            return CoachCheck.Rejected("Không thể kết luận đã đạt mục tiêu khi chưa có thời gian thực tế được xác nhận.")
        }
        // Số: mọi thời lượng phải thuộc tập phút của dữ liệu; ngày/đếm phải thuộc tập tương ứng; không có số lạ.
        var rest = durationRange.replace(text) { m -> "${m.groupValues[1]} ${m.groupValues[3]} ${m.groupValues[2]} ${m.groupValues[3]}" }
        val expanded = rest
        for (m in duration.findAll(expanded).toList().reversed()) {
            val v = minutesOf(m)
            if (v < 0 || v !in digest.allowedMinutes) return CoachCheck.Rejected("Số liệu thời lượng ngoài dữ liệu.")
            rest = rest.replaceRange(m.range, " ")
        }
        for (m in enMonthDayToken.findAll(rest).toList().reversed()) {
            val normalized = m.value.trim().replace(Rx.ascii("""\s+"""), " ")
            val matched = digest.allowedDates.any { it.equals(normalized, ignoreCase = true) }
            if (!matched) return CoachCheck.Rejected("Ngày ngoài dữ liệu.")
            rest = rest.replaceRange(m.range, " ")
        }
        for (m in dateToken.findAll(rest).toList().reversed()) {
            val parts = m.value.split('/')
            val norm = "%02d/%02d".format(parts[0].toInt(), parts[1].toInt())
            if (norm !in digest.allowedDates && !(parts[0].toInt() in digest.allowedCounts && parts[1].toInt() in digest.allowedCounts)) {
                return CoachCheck.Rejected("Ngày/phân số ngoài dữ liệu.")
            }
            rest = rest.replaceRange(m.range, " ")
        }
        for (m in anyNumber.findAll(rest)) {
            val v = m.value.toIntOrNull() ?: return CoachCheck.Rejected("Số không đọc được.")
            // Số trần chỉ hợp lệ khi chính là một số đếm hoặc một số phút CÓ trong dữ liệu ("đi từ 10 lên 20, 30 rồi 40 phút").
            if (v !in digest.allowedCounts && v !in digest.allowedMinutes) return CoachCheck.Rejected("Số liệu ngoài dữ liệu.")
        }
        return CoachCheck.Ok
    }

    /** Lọc đề xuất mục tiêu của AI: đúng Tag/Category có thật, mức hợp lệ, không trùng mục tiêu đang chạy; tối đa 2. */
    fun validSuggestions(
        raw: List<Map<String, Any?>>,
        tags: List<Tag>,
        goals: List<Goal>
    ): List<CoachSuggestion> {
        val activeGoals = goals.groupBy { it.groupId }.values
            .filter { GoalRules.groupState(it) == GoalGroupState.ACTIVE }.mapNotNull { GoalRules.latest(it) }
        val out = ArrayList<CoachSuggestion>()
        for (s in raw) {
            if (out.size >= 2) break
            val type = (s["targetType"] as? String)?.trim()?.lowercase()
            val target = (s["target"] as? String)?.trim().orEmpty()
            val kind = GoalKind.entries.firstOrNull { it.storageKey == (s["kind"] as? String)?.trim()?.uppercase() } ?: continue
            val period = GoalPeriod.entries.firstOrNull { it.storageKey == (s["period"] as? String)?.trim()?.uppercase() } ?: continue
            val minutes = (s["minutes"] as? Number)?.toInt() ?: continue
            val seconds = minutes * 60L
            if (GoalRules.checkTarget(period, seconds) is GoalRules.Check.Invalid) continue
            val (tType, key, label) = when (type) {
                "tag" -> {
                    val t = tags.firstOrNull { !it.isArchived && it.nameKey == TagRules.nameKey(target) } ?: continue
                    Triple(GoalTargetType.TAG, t.id, t.name)
                }
                "category" -> {
                    val norm = TagRules.nameKey(target)
                    val c = TimeCategory.fromKeyOrNull(target.lowercase())
                        ?: TimeCategory.entries.firstOrNull {
                            TagRules.nameKey(it.displayName) == norm || TagRules.nameKey(it.localizedName(AppLocale.EN)) == norm
                        }
                        ?: continue
                    Triple(GoalTargetType.CATEGORY, c.key, c.displayName)
                }
                else -> continue
            }
            if (activeGoals.any { it.targetType == tType && it.targetKey == key && it.kind == kind && it.period == period }) continue
            out += CoachSuggestion(tType, key, label, kind, period, seconds)
        }
        return out
    }

    /** Kiểm chứng các action item do AI gợi ý: tiêu đề qua [check], đối chiếu Tag/Category có thật, phút thuộc [CoachDigest.allowedMinutes]. */
    fun validActionItems(
        raw: List<Map<String, Any?>>,
        digest: CoachDigest,
        tags: List<Tag>
    ): List<CoachActionItem> {
        val out = ArrayList<CoachActionItem>()
        for (item in raw) {
            if (out.size >= 2) break
            val title = (item["title"] as? String)?.trim().orEmpty()
            if (title.isEmpty() || title.length > 120) continue
            if (check(title, digest) !is CoachCheck.Ok) continue
            val rawKind = (item["kind"] as? String)?.trim()?.uppercase()
            var kind = CoachActionKind.entries.firstOrNull { it.storageKey == rawKind } ?: CoachActionKind.PLAN
            val target = (item["target"] as? String)?.trim().orEmpty()
            var catKey: String? = null
            var tagId: String? = null
            var label: String? = null
            if (target.isNotEmpty()) {
                val matchedTag = tags.firstOrNull { !it.isArchived && it.nameKey == TagRules.nameKey(target) }
                if (matchedTag != null) {
                    tagId = matchedTag.id
                    catKey = matchedTag.category.key
                    label = matchedTag.name
                } else {
                    val norm = TagRules.nameKey(target)
                    val matchedCat = TimeCategory.fromKeyOrNull(target.lowercase())
                        ?: TimeCategory.entries.firstOrNull {
                            TagRules.nameKey(it.displayName) == norm || TagRules.nameKey(it.localizedName(AppLocale.EN)) == norm
                        }
                    if (matchedCat != null) {
                        catKey = matchedCat.key
                        label = matchedCat.displayName
                    }
                }
            }
            // Nếu AI gợi ý rà soát kế hoạch dự kiến / lịch có sẵn -> dùng CTA "Rà lịch" / "Review".
            val titleKey = TagRules.nameKey(title)
            if (kind == CoachActionKind.PLAN && (
                    titleKey.contains("ra lai") ||
                        titleKey.contains("kiem tra ke hoach") ||
                        titleKey.contains("ke hoach du kien") ||
                        titleKey.contains("review plan") ||
                        titleKey.contains("review schedule") ||
                        titleKey.contains("planned block")
                    )
            ) {
                kind = CoachActionKind.REVIEW_SCHEDULE
            }
            // Không cho phép gợi ý "Gắn Tag" vào danh mục chưa từng có Tag nào hoạt động.
            if (kind == CoachActionKind.TAG) {
                val hasActiveTagInScope = tags.any { t ->
                    !t.isArchived && (tagId == t.id || (catKey != null && t.category.key == catKey))
                }
                if (!hasActiveTagInScope) continue
            }
            val rawMins = (item["minutes"] as? Number)?.toInt()
            val verifiedMins = rawMins?.takeIf { it in 5..480 && it in digest.allowedMinutes }
            out += CoachActionItem(
                title = title,
                kind = kind,
                targetCategoryKey = catKey,
                targetTagId = tagId,
                targetLabel = label,
                durationMinutes = verifiedMins
            )
        }
        return out
    }

    /** Tách câu đơn giản an toàn trên ICU/JVM mà không cắt nhầm số thập phân. */
    private fun splitSentencesPlain(text: String): List<String> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return emptyList()
        val sentences = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            cur.append(ch)
            val isTerminator = ch == '.' || ch == '!' || ch == '?' || ch == '\n'
            val nextIsBoundary = i == cleaned.lastIndex || cleaned[i + 1].isWhitespace()
            val prevIsDigit = ch == '.' && i > 0 && cleaned[i - 1].isDigit() && i < cleaned.lastIndex && cleaned[i + 1].isDigit()
            if (isTerminator && nextIsBoundary && !prevIsDigit) {
                val s = cur.toString().trim()
                if (s.isNotEmpty()) sentences += s
                cur.setLength(0)
            }
            i++
        }
        val tail = cur.toString().trim()
        if (tail.isNotEmpty()) sentences += tail
        return sentences
    }

    /** Kiểm chứng toàn bộ đầu ra có cấu trúc của Coach (kể cả fallback từ [rawStory]). Mọi phần đều phải qua [check]. */
    fun checkStructured(
        rawStory: String?,
        rawHeadline: String? = null,
        rawHighlights: List<String> = emptyList(),
        rawWatchout: String? = null,
        rawActions: List<Map<String, Any?>> = emptyList(),
        digest: CoachDigest,
        tags: List<Tag>
    ): CoachStructuredCheck {
        val headlineClean = rawHeadline?.trim()?.takeIf { it.isNotEmpty() }
        val highlightsClean = rawHighlights.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }.take(3)
        val watchoutClean = rawWatchout?.trim()?.takeIf { it.isNotEmpty() }
        val storyClean = rawStory?.trim()?.takeIf { it.isNotEmpty() }

        val canonicalStory = storyClean ?: buildList {
            if (headlineClean != null) add(headlineClean)
            addAll(highlightsClean)
            if (watchoutClean != null) add(watchoutClean)
        }.joinToString(" ").trim()

        if (canonicalStory.isEmpty()) return CoachStructuredCheck.Rejected("Lời kể trống.")
        when (val c = check(canonicalStory, digest)) {
            is CoachCheck.Rejected -> return CoachStructuredCheck.Rejected(c.reason)
            CoachCheck.Ok -> Unit
        }
        if (headlineClean != null) {
            val hc = check(headlineClean, digest)
            if (hc is CoachCheck.Rejected) return CoachStructuredCheck.Rejected(hc.reason)
        }
        for (h in highlightsClean) {
            val hCheck = check(h, digest)
            if (hCheck is CoachCheck.Rejected) return CoachStructuredCheck.Rejected(hCheck.reason)
        }
        if (watchoutClean != null) {
            val wc = check(watchoutClean, digest)
            if (wc is CoachCheck.Rejected) return CoachStructuredCheck.Rejected(wc.reason)
        }

        val fallbackSentences = splitSentencesPlain(canonicalStory)
        val finalHeadline = headlineClean ?: fallbackSentences.firstOrNull() ?: canonicalStory.take(120)
        val finalHighlights = if (highlightsClean.isNotEmpty()) {
            highlightsClean
        } else {
            fallbackSentences.drop(1).take(2)
        }
        val finalWatchout = watchoutClean ?: if (highlightsClean.isEmpty()) fallbackSentences.drop(3).firstOrNull() else null
        val verifiedActions = validActionItems(rawActions, digest, tags)

        return CoachStructuredCheck.Ok(
            story = canonicalStory,
            brief = CoachBrief(
                headline = finalHeadline,
                highlights = finalHighlights,
                watchout = finalWatchout,
                actionItems = verifiedActions
            )
        )
    }
}
