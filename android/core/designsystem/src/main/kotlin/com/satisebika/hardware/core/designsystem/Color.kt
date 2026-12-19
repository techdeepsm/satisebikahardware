package com.satisebika.hardware.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Bazaar Blue: a bright shopping-app look. Blue for the header and links, yellow for the main
 * action on a screen, green for open and in stock. Dynamic (wallpaper) colour is deliberately off.
 */
object Brand {
    val Blue = Color(0xFF1849C6)
    val BlueDark = Color(0xFF0F3596)
    val BlueDeep = Color(0xFF0B2560)
    val BlueLight = Color(0xFF2E5FD9)
    val BlueTint = Color(0xFFE8EEFC)
    val BlueSoft = Color(0xFFA9B7D6)
    val Yellow = Color(0xFFFFC831)
    val YellowTint = Color(0xFFFFF4D6)
    val YellowText = Color(0xFF7A5200)
    val Amber = Color(0xFFC98A00)
    val Bg = Color(0xFFF3F5F9)
    val Ink = Color(0xFF14181F)
    val Muted = Color(0xFF5B6474)
    val Open = Color(0xFF0E8A4A)
    val Closed = Color(0xFFD13B40)
    val Badge = Color(0xFFE5484D)

    // Soft tints behind icons and status rows (light theme).
    val OpenTint = Color(0xFFE6F4EC)
    val OpenText = Color(0xFF0B6E3B)
    val ClosedTint = Color(0xFFFDECEC)
    val Hairline = Color(0xFFE1E6EF)

    /** Text and icons on the blue header. */
    val OnBlueMuted = Color(0xFFD6E0FA)
}

internal val LightColors = lightColorScheme(
    primary = Brand.Blue,
    onPrimary = Color.White,
    primaryContainer = Brand.BlueTint,
    onPrimaryContainer = Brand.BlueDeep,
    secondary = Brand.BlueDark,
    onSecondary = Color.White,
    secondaryContainer = Brand.Yellow,
    onSecondaryContainer = Brand.Ink,
    tertiary = Brand.YellowText,
    onTertiary = Color.White,
    tertiaryContainer = Brand.YellowTint,
    onTertiaryContainer = Color(0xFF3D2900),
    background = Brand.Bg,
    onBackground = Brand.Ink,
    surface = Brand.Bg,
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFE3E8F2),
    onSurfaceVariant = Brand.Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = Color(0xFFEEF1F6),
    surfaceContainerHigh = Color(0xFFE8EBF2),
    surfaceContainerHighest = Color(0xFFE1E6EF),
    outline = Color(0xFF7C8596),
    outlineVariant = Brand.Hairline,
    error = Brand.Closed,
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFAFC4FF),
    onPrimary = Brand.BlueDeep,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = Color(0xFFAFC4FF),
    onSecondary = Brand.BlueDeep,
    secondaryContainer = Brand.Yellow,
    onSecondaryContainer = Brand.Ink,
    tertiary = Brand.Yellow,
    onTertiary = Color(0xFF3D2900),
    tertiaryContainer = Color(0xFF5A4300),
    onTertiaryContainer = Color(0xFFFFE08A),
    background = Color(0xFF0F131A),
    onBackground = Color(0xFFE4E7EE),
    surface = Color(0xFF0F131A),
    onSurface = Color(0xFFE4E7EE),
    surfaceVariant = Color(0xFF2A3140),
    onSurfaceVariant = Color(0xFFC2C8D4),
    surfaceContainerLowest = Color(0xFF181D26),
    surfaceContainerLow = Color(0xFF151A22),
    surfaceContainer = Color(0xFF1C222C),
    surfaceContainerHigh = Color(0xFF242B37),
    surfaceContainerHighest = Color(0xFF2E3542),
    outline = Color(0xFF8E96A6),
    outlineVariant = Color(0xFF2E3542),
    error = Color(0xFFFFB4AB),
)
