package com.satisebika.hardware.core.localisation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText

/**
 * The language the UI is drawn in. Set once at the top of the app from the user's
 * preference, so switching বাংলা / English redraws instantly without restarting the activity.
 */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.Default }

/** Text in the current UI language, falling back to the other language when one is blank. */
@Composable
@ReadOnlyComposable
fun LocalizedText.resolve(): String = get(LocalAppLanguage.current)

/** Shorthand for building UI strings in code: `tr("হোম", "Home")`. */
fun tr(bn: String, en: String) = LocalizedText(bn = bn, en = en)
