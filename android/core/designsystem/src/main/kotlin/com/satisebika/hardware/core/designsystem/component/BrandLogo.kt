package com.satisebika.hardware.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satisebika.hardware.core.designsystem.Brand

/**
 * The shop's mark: an orange roof over "স" on a rounded tile. The shop app uses navy,
 * the admin app gold, so the two launchers and headers are easy to tell apart.
 */
@Composable
fun BrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    background: Color = Brand.Navy,
    roof: Color = Brand.Orange,
    letter: Color = Color.White,
) {
    Box(
        modifier.size(size).background(background, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val roofPath = Path().apply {
                moveTo(w * 0.2f, h * 0.46f)
                lineTo(w * 0.5f, h * 0.23f)
                lineTo(w * 0.8f, h * 0.46f)
            }
            drawPath(roofPath, roof, style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(roof, radius = w * 0.035f, center = Offset(w * 0.5f, h * 0.23f))
        }
        Text(
            "স",
            color = letter,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            modifier = Modifier.offset(y = size * 0.12f),
        )
    }
}
