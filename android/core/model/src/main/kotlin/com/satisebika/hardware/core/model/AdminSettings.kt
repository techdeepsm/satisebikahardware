package com.satisebika.hardware.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** One opening shift while it is being edited; unlike [Shift] it may be out of order until saved. */
data class ShiftDraft(val start: LocalTime, val end: LocalTime)

/** The Store settings form. */
data class StoreSettingsDraft(
    val nameBn: String = "",
    val nameEn: String = "",
    val taglineBn: String = "",
    val taglineEn: String = "",
    val addressBn: String = "",
    val addressEn: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    /** Days with no shifts are closed. */
    val weeklyHours: Map<DayOfWeek, List<ShiftDraft>> = emptyMap(),
    /** Sorted, no repeats. */
    val holidays: List<LocalDate> = emptyList(),
    val logoUrl: String? = null,
    val defaultLanguage: AppLanguage = AppLanguage.BN,
    val theme: StoreTheme = StoreTheme.CLASSIC,
)

enum class SettingsProblem { NAME_MISSING, PHONE_INVALID, WHATSAPP_INVALID, HOURS_INVALID }

/** One switch on the Features screen, with the words shown beside it. */
data class FeatureSwitch(
    val key: String,
    val title: LocalizedText,
    val help: LocalizedText,
    val enabled: Boolean,
)
