package com.timewallet.mvp.domain.i18n

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Resolved UI & content presentation locale supported by Time Wallet.
 * Language is strictly an interaction/presentation property — persisted records and canonical IDs never mutate.
 */
enum class AppLocale(val tag: String, val javaLocale: Locale) {
    VI("vi", Locale("vi", "VN")),
    EN("en", Locale.US);

    fun tr(vi: String, en: String): String = if (this == VI) vi else en

    companion object {
        fun fromSystemLocale(systemLocale: Locale = Locale.getDefault()): AppLocale =
            if (systemLocale.language.equals("vi", ignoreCase = true)) VI else EN

        fun fromTagOrNull(raw: String?): AppLocale? = when (raw?.trim()?.lowercase(Locale.ROOT)) {
            "vi", "vi-vn", "vi_vn" -> VI
            "en", "en-us", "en-gb", "en_us", "en_gb" -> EN
            else -> null
        }
    }
}

/**
 * User-selected language preference in Settings.
 * Defaults to [SYSTEM] on first launch, resolving unsupported device locales to English.
 */
enum class AppLanguage(val storageKey: String) {
    SYSTEM("system"),
    VI("vi"),
    EN("en");

    fun resolve(systemLocale: Locale = Locale.getDefault()): AppLocale = when (this) {
        SYSTEM -> AppLocale.fromSystemLocale(systemLocale)
        VI -> AppLocale.VI
        EN -> AppLocale.EN
    }

    fun label(locale: AppLocale): String = when (this) {
        SYSTEM -> locale.tr("Theo thiết bị", "Follow device")
        VI -> locale.tr("Tiếng Việt", "Vietnamese")
        EN -> locale.tr("Tiếng Anh (English)", "English")
    }

    fun subtitle(locale: AppLocale, resolvedSystemLocale: AppLocale): String = when (this) {
        SYSTEM -> locale.tr(
            "Hiện tại: ${if (resolvedSystemLocale == AppLocale.VI) "Tiếng Việt" else "English"} (mặc định English nếu ngôn ngữ khác)",
            "Current: ${if (resolvedSystemLocale == AppLocale.VI) "Vietnamese" else "English"} (falls back to English)"
        )
        VI -> locale.tr("Luôn hiển thị giao diện và Wally bằng tiếng Việt", "Always display the app and Wally in Vietnamese")
        EN -> locale.tr("Luôn hiển thị giao diện và Wally bằng tiếng Anh", "Always display the app and Wally in English")
    }

    companion object {
        fun fromStorage(raw: String?): AppLanguage =
            entries.firstOrNull { it.storageKey.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Locale-aware formatting for duration, dates, weekdays, and compact metrics.
 */
object AppTimeFormat {
    private val viShortFmt = DateTimeFormatter.ofPattern("EEE, dd/MM", Locale("vi", "VN"))
    private val enShortFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
    private val viMonthDayFmt = DateTimeFormatter.ofPattern("dd/MM", Locale("vi", "VN"))
    private val enMonthDayFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    private val viWeekdayFmt = DateTimeFormatter.ofPattern("EEE", Locale("vi", "VN"))
    private val enWeekdayFmt = DateTimeFormatter.ofPattern("EEE", Locale.US)
    private val viMonthYearFmt = DateTimeFormatter.ofPattern("'Tháng' MM/yyyy", Locale("vi", "VN"))
    private val enMonthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
    private val viFullFmt = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Locale("vi", "VN"))
    private val enFullFmt = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US)
    private val viDayHeaderFmt = DateTimeFormatter.ofPattern("dd MMMM, yyyy", Locale("vi", "VN"))
    private val enDayHeaderFmt = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)

    fun hourSuffix(locale: AppLocale): String = "h"

    fun minuteSuffix(locale: AppLocale): String = if (locale == AppLocale.VI) "p" else "m"

    fun lessThanOneMinute(locale: AppLocale): String = if (locale == AppLocale.VI) "< 1p" else "< 1m"

    fun compactDuration(seconds: Long, locale: AppLocale = AppLocale.VI): String {
        val safe = seconds.coerceAtLeast(0L)
        val totalMins = (safe + 30L) / 60L
        val mSuffix = minuteSuffix(locale)
        if (totalMins == 0L && safe > 0L) return lessThanOneMinute(locale)
        if (totalMins == 0L) return "0$mSuffix"
        val h = totalMins / 60L
        val m = totalMins % 60L
        return when {
            h > 0L && m > 0L -> "${h}h ${m}$mSuffix"
            h > 0L -> "${h}h"
            else -> "${m}$mSuffix"
        }
    }

    fun compactMinutes(minutes: Int, locale: AppLocale = AppLocale.VI): String =
        compactDuration(minutes.coerceAtLeast(0) * 60L, locale)

    fun compactMinutesTight(minutes: Long, locale: AppLocale = AppLocale.VI): String {
        val m = minutes.coerceAtLeast(0L)
        val h = m / 60L
        val rem = m % 60L
        val mSuffix = minuteSuffix(locale)
        return when {
            h > 0L && rem > 0L -> "${h}h ${rem}$mSuffix"
            h > 0L -> "${h}h"
            else -> "${rem}$mSuffix"
        }
    }

    fun relativeDateTitle(date: LocalDate, today: LocalDate, locale: AppLocale): String {
        val suffix = date.format(if (locale == AppLocale.VI) viMonthDayFmt else enMonthDayFmt)
        return when (date) {
            today -> locale.tr("Hôm nay · $suffix", "Today · $suffix")
            today.plusDays(1) -> locale.tr("Ngày mai · $suffix", "Tomorrow · $suffix")
            today.minusDays(1) -> locale.tr("Hôm qua · $suffix", "Yesterday · $suffix")
            else -> date.format(if (locale == AppLocale.VI) viShortFmt else enShortFmt)
        }
    }

    fun shortDate(date: LocalDate, locale: AppLocale): String =
        date.format(if (locale == AppLocale.VI) viShortFmt else enShortFmt)

    fun shortMonthDay(date: LocalDate, locale: AppLocale): String =
        date.format(if (locale == AppLocale.VI) viMonthDayFmt else enMonthDayFmt)

    fun shortWeekday(date: LocalDate, locale: AppLocale): String =
        date.format(if (locale == AppLocale.VI) viWeekdayFmt else enWeekdayFmt)

    fun monthYear(date: LocalDate, locale: AppLocale): String =
        date.format(if (locale == AppLocale.VI) viMonthYearFmt else enMonthYearFmt)

    fun fullDate(date: LocalDate, locale: AppLocale): String =
        date.format(if (locale == AppLocale.VI) viFullFmt else enFullFmt)

    fun journalDayHeader(date: LocalDate, locale: AppLocale): String =
        date.format(if (locale == AppLocale.VI) viDayHeaderFmt else enDayHeaderFmt)
}
