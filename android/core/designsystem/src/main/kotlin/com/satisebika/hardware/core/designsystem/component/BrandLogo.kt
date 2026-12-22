package com.satisebika.hardware.core.designsystem.component

import androidx.compose.foundation.Canvas
import kotlinx.coroutines.delay
import com.satisebika.hardware.core.designsystem.rememberReduceMotion
import com.satisebika.hardware.core.designsystem.SatisebikaHeader
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satisebika.hardware.core.designsystem.Brand

/**
 * The shop's mark: a blue roof over "স" on a rounded yellow tile, which stands out on the
 * blue header in both apps.
 */
@Composable
fun BrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    background: Color = Brand.Yellow,
    roof: Color = Brand.Blue,
    letter: Color = Brand.Ink,
    /** How much of the roof is drawn, 0 to 1 (the opening animation draws it in). */
    roofProgress: Float = 1f,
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
            val shown = if (roofProgress >= 1f) {
                roofPath
            } else {
                val measure = PathMeasure().apply { setPath(roofPath, false) }
                Path().also { measure.getSegment(0f, measure.length * roofProgress.coerceIn(0f, 1f), it, true) }
            }
            if (roofProgress > 0f) {
                drawPath(shown, roof, style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (roofProgress >= 0.5f) drawCircle(roof, radius = w * 0.035f, center = Offset(w * 0.5f, h * 0.23f))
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

/**
 * The opening animation: the logo pops in on the blue background, its roof draws over "স"
 * and the shop's name fades up, then [onDone] runs. Shows for about a second.
 */
@Composable
fun LogoIntro(title: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val still = rememberReduceMotion()
    val pop = remember { Animatable(if (still) 1f else 0.6f) }
    val roof = remember { Animatable(if (still) 1f else 0f) }
    val text = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (still) {
            delay(250)
        } else {
            pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f))
            roof.animateTo(1f, tween(420))
            text.animateTo(1f, tween(260))
            delay(220)
        }
        onDone()
    }
    Box(modifier.fillMaxSize().background(SatisebikaHeader.color), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLogo(
                size = 96.dp,
                roofProgress = roof.value,
                modifier = Modifier.scale(pop.value).alpha(((pop.value - 0.6f) / 0.4f).coerceIn(0f, 1f)),
            )
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                modifier = Modifier.padding(top = 18.dp).alpha(text.value).offset(y = (8 * (1f - text.value)).dp),
            )
        }
    }
}
