package com.satisebika.hardware.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.model.StoreTheme

private val SatisebikaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SatisebikaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    storeTheme: StoreTheme = StoreTheme.CLASSIC,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = storeColorScheme(storeTheme, darkTheme),
        typography = SatisebikaTypography,
        shapes = SatisebikaShapes,
        content = content,
    )
}
