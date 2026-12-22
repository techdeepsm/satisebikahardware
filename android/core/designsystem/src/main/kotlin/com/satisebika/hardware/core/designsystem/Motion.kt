package com.satisebika.hardware.core.designsystem

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Small motion pieces shared by both apps. Each one checks the phone's "Remove animations"
 * setting (animator duration scale 0) and then shows its end state without moving.
 */

/** True when the phone's "Remove animations" setting is on. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** A soft light band that sweeps across a placeholder while content loads. */
fun Modifier.shimmer(): Modifier = composed {
    if (rememberReduceMotion()) return@composed this
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerProgress",
    )
    drawWithContent {
        drawContent()
        val band = size.width * 0.6f
        val start = progress * size.width
        drawRect(
            Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0f)),
                start = Offset(start - band, 0f),
                end = Offset(start, size.height),
            ),
        )
    }
}

/** A dot that gently grows and fades, to show something is live (the shop is open now). */
@Composable
fun PulsingDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    val still = rememberReduceMotion()
    Box(modifier.size(size * 2), contentAlignment = Alignment.Center) {
        if (!still) {
            val transition = rememberInfiniteTransition(label = "pulse")
            val grow by transition.animateFloat(
                initialValue = 1f,
                targetValue = 2.2f,
                animationSpec = infiniteRepeatable(tween(1_400, easing = FastOutSlowInEasing), RepeatMode.Restart),
                label = "pulseScale",
            )
            Box(
                Modifier.size(size).scale(grow)
                    .background(color.copy(alpha = (0.45f * (2.2f - grow) / 1.2f).coerceIn(0f, 0.45f)), CircleShape),
            )
        }
        Box(Modifier.size(size).background(color, CircleShape))
    }
}

/** A number that rolls up from 0 to [target] when first shown, and moves smoothly when it changes. */
@Composable
fun animatedNumber(target: Double, durationMillis: Int = 900): Double {
    val still = rememberReduceMotion()
    val value = remember { Animatable(if (still) target.toFloat() else 0f) }
    LaunchedEffect(target, still) {
        if (still) value.snapTo(target.toFloat()) else value.animateTo(target.toFloat(), tween(durationMillis, easing = FastOutSlowInEasing))
    }
    return if (value.value == target.toFloat()) target else value.value.toDouble()
}

/** 0 to 1 once when first shown, for a chart line that draws itself in. */
@Composable
fun drawInProgress(key: Any? = Unit, durationMillis: Int = 1_000): Float {
    val still = rememberReduceMotion()
    val value = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key, still) { if (!still) value.animateTo(1f, tween(durationMillis, easing = FastOutSlowInEasing)) }
    return value.value
}

/** A green circle with a tick that draws itself, shown after something is saved or sent. */
@Composable
fun SavedTick(modifier: Modifier = Modifier, size: Dp = 72.dp, color: Color = Brand.Open, onDone: () -> Unit = {}) {
    val still = rememberReduceMotion()
    val ring = remember { Animatable(if (still) 1f else 0f) }
    val tick = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            ring.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            tick.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        }
        onDone()
    }
    Canvas(modifier.size(size)) {
        val stroke = this.size.minDimension * 0.08f
        val radius = this.size.minDimension / 2f - stroke
        drawCircle(color.copy(alpha = 0.14f * ring.value), radius = radius)
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * ring.value,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (tick.value > 0f) {
            val w = this.size.width
            val h = this.size.height
            val full = Path().apply {
                moveTo(w * 0.30f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.66f)
                lineTo(w * 0.71f, h * 0.38f)
            }
            val measure = PathMeasure().apply { setPath(full, false) }
            val part = Path()
            measure.getSegment(0f, measure.length * tick.value, part, true)
            drawPath(part, color, style = Stroke(width = stroke * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** How screens come and go in both apps: a short fade with a small slide, never a jump. */
object ScreenMotion {
    private const val IN_MS = 260
    private const val OUT_MS = 180
    private const val SHIFT = 10 // a tenth of the width

    val enter: EnterTransition =
        fadeIn(tween(IN_MS, delayMillis = 40)) + slideInHorizontally(tween(IN_MS, easing = FastOutSlowInEasing)) { it / SHIFT }
    val exit: ExitTransition = fadeOut(tween(OUT_MS))
    val popEnter: EnterTransition = fadeIn(tween(IN_MS, delayMillis = 40))
    val popExit: ExitTransition =
        fadeOut(tween(OUT_MS)) + slideOutHorizontally(tween(OUT_MS, easing = FastOutSlowInEasing)) { it / SHIFT }
}
