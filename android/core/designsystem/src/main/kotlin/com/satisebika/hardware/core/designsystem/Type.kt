package com.satisebika.hardware.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Body text: Hind Siliguri covers Bengali and Latin in one face. */
val HindSiliguri = FontFamily(
    Font(R.font.hind_siliguri_regular, FontWeight.Normal),
    Font(R.font.hind_siliguri_medium, FontWeight.Medium),
    Font(R.font.hind_siliguri_semibold, FontWeight.SemiBold),
    Font(R.font.hind_siliguri_bold, FontWeight.Bold),
)

/** Headings: Baloo Da 2 is a variable font; one file serves every weight (API 26+, regular below). */
@OptIn(ExperimentalTextApi::class)
val BalooDa2 = FontFamily(
    Font(R.font.baloo_da_2, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.baloo_da_2, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.baloo_da_2, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val base = Typography()

private fun TextStyle.heading(weight: FontWeight) = copy(fontFamily = BalooDa2, fontWeight = weight)

// Bengali conjuncts sit taller than Latin, so body line heights are a little looser than Material's.
private fun TextStyle.body(lineHeight: Int) = copy(fontFamily = HindSiliguri, lineHeight = lineHeight.sp)

val SatisebikaTypography = Typography(
    displayLarge = base.displayLarge.heading(FontWeight.Bold),
    displayMedium = base.displayMedium.heading(FontWeight.Bold),
    displaySmall = base.displaySmall.heading(FontWeight.Bold),
    headlineLarge = base.headlineLarge.heading(FontWeight.Bold),
    headlineMedium = base.headlineMedium.heading(FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.heading(FontWeight.SemiBold),
    titleLarge = base.titleLarge.heading(FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontFamily = HindSiliguri, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontFamily = HindSiliguri, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.body(26),
    bodyMedium = base.bodyMedium.body(22),
    bodySmall = base.bodySmall.body(18),
    labelLarge = base.labelLarge.copy(fontFamily = HindSiliguri, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontFamily = HindSiliguri, fontWeight = FontWeight.Medium),
    labelSmall = base.labelSmall.copy(fontFamily = HindSiliguri, fontWeight = FontWeight.Medium),
)
