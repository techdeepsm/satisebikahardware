package com.satisebika.hardware.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Noto Sans Bengali covers Bengali, Latin and the rupee sign in one clean face. */
val NotoSansBengali = FontFamily(
    Font(R.font.noto_sans_bengali_regular, FontWeight.Normal),
    Font(R.font.noto_sans_bengali_medium, FontWeight.Medium),
    Font(R.font.noto_sans_bengali_semibold, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali_bold, FontWeight.Bold),
    Font(R.font.noto_sans_bengali_extrabold, FontWeight.ExtraBold),
)

private val base = Typography()

private fun TextStyle.heading(weight: FontWeight) = copy(fontFamily = NotoSansBengali, fontWeight = weight)

// Bengali conjuncts sit taller than Latin, so body line heights are a little looser than Material's.
private fun TextStyle.body(lineHeight: Int) = copy(fontFamily = NotoSansBengali, lineHeight = lineHeight.sp)

val SatisebikaTypography = Typography(
    displayLarge = base.displayLarge.heading(FontWeight.ExtraBold),
    displayMedium = base.displayMedium.heading(FontWeight.ExtraBold),
    displaySmall = base.displaySmall.heading(FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.heading(FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.heading(FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.heading(FontWeight.ExtraBold),
    titleLarge = base.titleLarge.heading(FontWeight.ExtraBold).copy(fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = base.titleMedium.copy(fontFamily = NotoSansBengali, fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.copy(fontFamily = NotoSansBengali, fontWeight = FontWeight.Bold),
    bodyLarge = base.bodyLarge.body(26),
    bodyMedium = base.bodyMedium.body(22),
    bodySmall = base.bodySmall.body(18),
    labelLarge = base.labelLarge.copy(fontFamily = NotoSansBengali, fontWeight = FontWeight.Bold),
    labelMedium = base.labelMedium.copy(fontFamily = NotoSansBengali, fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontFamily = NotoSansBengali, fontWeight = FontWeight.SemiBold),
)
