package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale

/**
 * Lời chào TRANG TRÍ một câu trên Dashboard (không phải câu trả lời của Wally, không gọi API).
 * WALLY API-FIRST: tab Wally KHÔNG còn trả lời lời chào cục bộ; mọi tin nhắn ở đó do Cloud AI xử lý.
 */
object WallyGreeting {

    private fun partOfDay(hour: Int, locale: AppLocale): String = if (locale == AppLocale.EN) {
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            in 18..23 -> "Good evening"
            else -> "Late night"
        }
    } else {
        when (hour) {
            in 5..10 -> "buổi sáng"
            in 11..12 -> "buổi trưa"
            in 13..17 -> "buổi chiều"
            in 18..23 -> "buổi tối"
            else -> "buổi khuya"
        }
    }

    // v1.0.11: một câu ngắn; 0-4h không chào "buổi tối".
    fun dashboardLine(hour: Int, locale: AppLocale = AppLocale.VI): String = if (locale == AppLocale.EN) {
        if (hour in 0..4) "Getting late — remember to get some rest!" else "${partOfDay(hour, locale)}!"
    } else {
        if (hour in 0..4) "Khuya rồi, nhớ nghỉ ngơi nhé!" else "Chào ${partOfDay(hour, locale)}!"
    }
}
