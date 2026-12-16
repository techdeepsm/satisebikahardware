package com.satisebika.hardware.core.localisation

import com.satisebika.hardware.core.model.AppLanguage
import java.time.LocalTime
import java.util.Locale

object Formatting {
    private const val BENGALI_ZERO = '০'

    /** "8:30" -> "৮:৩০". Only ASCII digits are changed. */
    fun toBengaliDigits(text: String): String = buildString(text.length) {
        text.forEach { c -> append(if (c in '0'..'9') BENGALI_ZERO + (c - '0') else c) }
    }

    fun digits(text: String, language: AppLanguage): String =
        if (language == AppLanguage.BN) toBengaliDigits(text) else text

    /**
     * 12-hour time as people in the shop say it.
     * BN: "সকাল ৮:০০", "দুপুর ১:৩০", "বিকেল ৪:৩০", "সন্ধ্যা ৭:০০", "রাত ৯:০০". EN: "8:00 AM".
     */
    fun time(time: LocalTime, language: AppLanguage): String {
        val hour12 = (time.hour % 12).let { if (it == 0) 12 else it }
        val clock = String.format(Locale.US, "%d:%02d", hour12, time.minute)
        return when (language) {
            AppLanguage.EN -> "$clock ${if (time.hour < 12) "AM" else "PM"}"
            AppLanguage.BN -> "${bengaliDayPart(time.hour)} ${toBengaliDigits(clock)}"
        }
    }

    private fun bengaliDayPart(hour: Int): String = when (hour) {
        in 4..11 -> "সকাল"
        in 12..15 -> "দুপুর"
        in 16..17 -> "বিকেল"
        in 18..19 -> "সন্ধ্যা"
        else -> "রাত"
    }
}
