package com.satisebika.hardware.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.model.StoreTheme

private val SatisebikaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** The colour of the solid header at the top of screens: blue, or the owner's preset colour. */
private val LocalHeaderColor = staticCompositionLocalOf { Brand.Blue }

/**
 * True for content drawn inside the solid header (the search box and open status on Home),
 * so a section can switch to its on-header look.
 */
val LocalOnHeader = compositionLocalOf { false }

object SatisebikaHeader {
    /** The header colour for the current store preset. White text sits on it in both modes. */
    val color: Color
        @Composable @ReadOnlyComposable
        get() = LocalHeaderColor.current
}

@Composable
fun SatisebikaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    storeTheme: StoreTheme = StoreTheme.CLASSIC,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalHeaderColor provides storeHeaderColor(storeTheme)) {
        MaterialTheme(
            colorScheme = storeColorScheme(storeTheme, darkTheme),
            typography = SatisebikaTypography,
            shapes = SatisebikaShapes,
            content = content,
        )
    }
}
