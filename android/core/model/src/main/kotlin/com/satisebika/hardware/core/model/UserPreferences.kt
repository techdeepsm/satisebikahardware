package com.satisebika.hardware.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val language: AppLanguage = AppLanguage.Default,
    /** False until the person picks a language; until then the shop's default language is used. */
    val languageChosen: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true,
)

/** The language to show: the person's own choice, or else the shop's default. */
fun UserPreferences.languageOr(storeDefault: AppLanguage): AppLanguage = if (languageChosen) language else storeDefault
