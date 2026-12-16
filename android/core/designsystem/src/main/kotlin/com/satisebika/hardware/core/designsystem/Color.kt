package com.satisebika.hardware.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Brand colours from the spec. Dynamic (wallpaper) colour is deliberately off. */
object Brand {
    val Navy = Color(0xFF14213D)
    val NavyLight = Color(0xFF2B3A5C)
    val NavyDark = Color(0xFF0B1426)
    val Orange = Color(0xFFF26B1D)
    val OrangeDark = Color(0xFFC4500E)
    val Gold = Color(0xFFF8C64A)
    val OffWhite = Color(0xFFFAF7F2)
    val Ink = Color(0xFF1B1B1F)
    val Open = Color(0xFF1E8E3E)
    val Closed = Color(0xFFC62828)

    // Soft tints behind icons and status rows (light theme).
    val OrangeTint = Color(0xFFFFF1E8)
    val NavyTint = Color(0xFFEEF1F8)
    val OpenTint = Color(0xFFE6F4EA)
    val OpenText = Color(0xFF17692F)
    val ClosedTint = Color(0xFFFDECEC)
    val Hairline = Color(0xFFECE6DC)
}

internal val LightColors = lightColorScheme(
    primary = Brand.Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE2F2),
    onPrimaryContainer = Brand.NavyDark,
    secondary = Brand.Orange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBC9),
    onSecondaryContainer = Color(0xFF3A1300),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color.White,
    tertiaryContainer = Brand.Gold,
    onTertiaryContainer = Color(0xFF261A00),
    background = Brand.OffWhite,
    onBackground = Brand.Ink,
    surface = Brand.OffWhite,
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFEDE7DE),
    onSurfaceVariant = Color(0xFF4B4740),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2EC),
    surfaceContainer = Color(0xFFF1ECE5),
    surfaceContainerHigh = Color(0xFFEBE6DF),
    surfaceContainerHighest = Color(0xFFE5E0D9),
    outline = Color(0xFF7D776E),
    outlineVariant = Brand.Hairline,
    error = Brand.Closed,
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFB7C5EB),
    onPrimary = Brand.NavyDark,
    primaryContainer = Brand.NavyLight,
    onPrimaryContainer = Color(0xFFDCE2F2),
    secondary = Color(0xFFFFB68F),
    onSecondary = Color(0xFF5A2100),
    secondaryContainer = Brand.OrangeDark,
    onSecondaryContainer = Color.White,
    tertiary = Brand.Gold,
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5B4300),
    onTertiaryContainer = Color(0xFFFFDF9A),
    background = Color(0xFF10141F),
    onBackground = Color(0xFFE4E2E6),
    surface = Color(0xFF10141F),
    onSurface = Color(0xFFE4E2E6),
    surfaceVariant = Color(0xFF2E3340),
    onSurfaceVariant = Color(0xFFC6C6D0),
    surfaceContainerLowest = Color(0xFF0B0E16),
    surfaceContainerLow = Color(0xFF161B27),
    surfaceContainer = Color(0xFF1A1F2C),
    surfaceContainerHigh = Color(0xFF242A37),
    surfaceContainerHighest = Color(0xFF2F3542),
    outline = Color(0xFF8F909A),
    outlineVariant = Color(0xFF2E3340),
    error = Color(0xFFFFB4AB),
)
