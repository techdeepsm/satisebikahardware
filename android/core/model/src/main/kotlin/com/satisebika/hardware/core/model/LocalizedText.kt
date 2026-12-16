package com.satisebika.hardware.core.model

/** App languages. Bengali is the default. */
enum class AppLanguage(val code: String) {
    BN("bn"),
    EN("en"),
    ;

    companion object {
        val Default = BN
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: Default
    }
}

/**
 * Every customer-facing and admin-editable text is stored in both languages.
 * If one language is empty, the other is shown instead of a blank.
 */
data class LocalizedText(val bn: String, val en: String) {
    fun get(language: AppLanguage): String = when (language) {
        AppLanguage.BN -> bn.ifBlank { en }
        AppLanguage.EN -> en.ifBlank { bn }
    }

    companion object {
        val Empty = LocalizedText("", "")
    }
}
