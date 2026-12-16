package com.satisebika.hardware.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** One opening shift, e.g. 08:00-13:30. [end] is after [start] (no overnight shifts). */
data class Shift(val start: LocalTime, val end: LocalTime) {
    init {
        require(end.isAfter(start)) { "Shift end $end must be after start $start" }
    }
}

data class StoreSettings(
    val name: LocalizedText,
    val tagline: LocalizedText,
    val address: LocalizedText,
    val phone: String,
    val whatsapp: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** Split shifts per day. A day missing from the map, or with no shifts, is closed. */
    val weeklyHours: Map<DayOfWeek, List<Shift>>,
    val holidays: Set<LocalDate> = emptySet(),
    /** Owner's "closed today" switch. Applies only on [closedTodayDate]. */
    val closedTodayDate: LocalDate? = null,
    val logoUrl: String? = null,
    val defaultLanguage: AppLanguage = AppLanguage.BN,
    /** IANA zone the shop's hours are written in. */
    val timeZone: String = "Asia/Kolkata",
    /** The owner's colour preset for the whole app. */
    val theme: StoreTheme = StoreTheme.CLASSIC,
)

/** Colour presets. Each keeps readable contrast in light and dark mode. */
enum class StoreTheme(val code: String) {
    CLASSIC("classic"),
    FOREST("forest"),
    MAROON("maroon"),
    OCEAN("ocean"),
    ;

    companion object {
        fun fromCode(code: String?): StoreTheme = entries.firstOrNull { it.code == code } ?: CLASSIC
    }
}
