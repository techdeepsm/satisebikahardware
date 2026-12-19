package com.satisebika.hardware.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.satisebika.hardware.core.model.StoreTheme

/** The main colour of each preset, for both modes. Yellow stays the action colour in every preset. */
private data class PresetColors(
    val primary: Color,
    val container: Color,
    val onContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
)

private fun preset(theme: StoreTheme): PresetColors? = when (theme) {
    StoreTheme.CLASSIC -> null
    StoreTheme.FOREST -> PresetColors(
        Color(0xFF1F5135), Color(0xFFCDE8D5), Color(0xFF0B2A19),
        Color(0xFFA6D3B5), Color(0xFF0B2A19), Color(0xFF2E6B49), Color(0xFFCDE8D5),
    )
    StoreTheme.MAROON -> PresetColors(
        Color(0xFF6B1F33), Color(0xFFF4D9DF), Color(0xFF33091A),
        Color(0xFFF0B6C3), Color(0xFF3A0B1B), Color(0xFF8A2E46), Color(0xFFF4D9DF),
    )
    StoreTheme.OCEAN -> PresetColors(
        Color(0xFF0B4F6C), Color(0xFFCBE6F2), Color(0xFF002433),
        Color(0xFF8FCDE6), Color(0xFF002433), Color(0xFF1E6A8A), Color(0xFFCBE6F2),
    )
}

/** The full colour scheme for the owner's preset. */
fun storeColorScheme(theme: StoreTheme, dark: Boolean): ColorScheme {
    val base = if (dark) DarkColors else LightColors
    val p = preset(theme) ?: return base
    return if (dark) {
        base.copy(primary = p.darkPrimary, onPrimary = p.darkOnPrimary, primaryContainer = p.darkContainer, onPrimaryContainer = p.darkOnContainer)
    } else {
        base.copy(primary = p.primary, onPrimary = Color.White, primaryContainer = p.container, onPrimaryContainer = p.onContainer)
    }
}

/** The colour shown on a preset's swatch in Store settings. */
fun storeThemeSwatch(theme: StoreTheme): Color = preset(theme)?.primary ?: Brand.Blue

/** The solid header colour for the owner's preset; the same in light and dark mode. */
fun storeHeaderColor(theme: StoreTheme): Color = preset(theme)?.primary ?: Brand.Blue
