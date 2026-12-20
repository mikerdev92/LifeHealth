package com.health.lifeplus.ui.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors

/** Ring outline style. */
enum class RingFlame { None, Warm, Burning }

@Composable
fun GlowProgressRing(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    centerColor: Color? = null,
    centerAlpha: Float = 1f,
    /** Colors painted along the progress arc instead of one flat [color]. */
    gradient: List<Color>? = null,
    /** true: gradient spans the full circle (0%..100%); false: stretched over the drawn arc. */
    gradientAbsolute: Boolean = false,
    /** Bounce ("plump") the ring once the fill animation reaches its result. */
    plump: Boolean = false,
    plumpKey: Any? = null,
    /** Animated gradient outline around the ring. */
    flame: RingFlame = RingFlame.None,
    strokeRatio: Float = 0.085f,
    /** Soft wide glow drawn under the progress arc. */
    halo: Boolean = true,
    /** Color of the unfilled track; null uses [centerColor] / glass. */
    trackColor: Color? = null,
    /** Entrance 0→1 multiplied into [fraction] while drawing (see [rememberSyncedProgress]). */
    intro: State<Float>? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    if (com.health.lifeplus.ui.theme.LocalEffectsLevel.current == com.health.lifeplus.domain.EffectsLevel.LOW) {
        LowRing(fraction, color, modifier, centerColor, centerAlpha, gradient, gradientAbsolute, strokeRatio, trackColor, intro, content)
        return
    }
    val motion = rememberMotionEnabled()
    val colors = LocalLifePlusColors.current
    val fill = trackColor
        ?: (centerColor ?: colors.glass).copy(alpha = (centerColor ?: colors.glass).alpha * centerAlpha)
    val target = fraction.coerceIn(0f, 1f)
    // Eased in both directions with a speed-keeping spring; read only in the Canvas below,
    // so each frame redraws the ring without recomposing it or its content.
    val eased = rememberAnimatedFraction(target, durationMillis = 720, enabled = animate && motion)
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(target, plumpKey, plump, motion) {
        if (!plump || !motion || target <= 0.001f) {
            bounce.snapTo(1f)
            return@LaunchedEffect
        }
        delay(if (animate) 700L else 60L)
        bounce.animateTo(1.13f, tween(150, easing = FastOutSlowInEasing))
        bounce.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 320f))
    }
    val infinite = rememberInfiniteTransition(label = "ringShine")
    val shine by infinite.loopFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringShineSweep",
    )
    val spin by infinite.loopFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (flame == RingFlame.Burning) 2600 else 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringFlameSpin",
    )
    val flicker by infinite.loopFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringFlameFlicker",
    )
    val flamePalette = when (flame) {
        RingFlame.Burning -> listOf(
            Color(0xFFFF3D00), Color(0xFFFF9100), Color(0xFFFFD54F),
            Color(0xFFFF6D00), Color(0xFFD50000), Color(0xFFFF3D00),
        )
        RingFlame.Warm -> {
            val base = gradient?.lastOrNull() ?: color
            listOf(
                base.copy(alpha = 0.85f), Color(0xFFFFC46B), Color(0xFFFF8A65).copy(alpha = 0.7f),
                base.copy(alpha = 0.25f), Color(0xFFFFE0A3), base.copy(alpha = 0.85f),
            )
        }
        RingFlame.None -> emptyList()
    }
    Box(
        modifier.graphicsLayer {
            scaleX = bounce.value
            scaleY = bounce.value
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
            val stroke = size.minDimension * strokeRatio
            val outline = if (flame == RingFlame.None) 0f else stroke * 0.55f
            val diameter = size.minDimension - stroke * 1.8f - outline * 2.4f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arc = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = fill,
                radius = diameter / 2f - stroke * 0.55f,
                center = center,
            )
            if (flame != RingFlame.None) {
                val wave = if (motion) sin(flicker) else 0f
                val wave2 = if (motion) sin(flicker * 2f + 1.3f) else 0f
                val strong = flame == RingFlame.Burning
                val outerRadius = diameter / 2f + stroke * 0.5f + outline * 1.2f
                rotate(if (motion) spin else 0f, center) {
                    val brush = Brush.sweepGradient(flamePalette, center)
                    // soft heat haze
                    drawCircle(
                        brush = brush,
                        radius = outerRadius,
                        center = center,
                        alpha = (if (strong) 0.30f else 0.16f) + 0.08f * wave,
                        style = Stroke(width = outline * (if (strong) 3.6f else 2.6f) * (1f + 0.18f * wave2)),
                    )
                    // crisp flame edge
                    drawCircle(
                        brush = brush,
                        radius = outerRadius,
                        center = center,
                        alpha = if (strong) 0.95f else 0.7f,
                        style = Stroke(width = outline * (1f + 0.25f * wave)),
                    )
                }
                if (strong) {
                    rotate(if (motion) -spin * 1.6f else 0f, center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(Color.Transparent, Color(0xFFFFF59D).copy(alpha = 0.9f), Color.Transparent),
                                center,
                            ),
                            startAngle = 0f,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                            size = Size(outerRadius * 2f, outerRadius * 2f),
                            style = Stroke(width = outline * 0.7f, cap = StrokeCap.Round),
                        )
                    }
                }
            }
            drawArc(
                color = colors.track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            val animated = eased.value * (intro?.value ?: 1f)
            if (animated > 0.001f) {
                val sweep = 360f * animated
                val radius = diameter / 2f
                val capDeg = Math.toDegrees((stroke / 2f / radius).toDouble()).toFloat()
                val arcBrush: Brush? = gradient?.takeIf { it.size >= 2 }?.let { list ->
                    val span = if (gradientAbsolute) 1f else ((sweep + capDeg * 2f) / 360f).coerceIn(0.02f, 1f)
                    val stops = list.mapIndexed { i, c -> (span * i / list.lastIndex) to c }.toMutableList()
                    if (span < 1f) stops.add(1f to list.last())
                    Brush.sweepGradient(*stops.toTypedArray(), center = center)
                }
                val glowColor = if (gradientAbsolute) color else gradient?.lastOrNull() ?: color
                rotate(-90f - capDeg, center) {
                    if (halo) drawArc(
                        color = glowColor.copy(alpha = 0.26f),
                        startAngle = capDeg,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arc,
                        style = Stroke(width = stroke * 2.35f, cap = StrokeCap.Round),
                    )
                    if (arcBrush != null) {
                        drawArc(
                            brush = arcBrush,
                            startAngle = capDeg,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arc,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    } else {
                        drawArc(
                            color = color,
                            startAngle = capDeg,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arc,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                if (motion) {
                    val highlight = (28f).coerceAtMost(sweep)
                    val travel = (sweep - highlight).coerceAtLeast(0f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.78f),
                        startAngle = -90f + travel * shine,
                        sweepAngle = highlight,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arc,
                        style = Stroke(width = stroke * 0.72f, cap = StrokeCap.Round),
                    )
                }
            }
        }
        content()
    }
}

/**
 * Low effects: the ring is painted by its own box (no canvas child, no graphics layer, no
 * flame, halo, shine or bounce); only [content] is a child.
 */
@Composable
private fun LowRing(
    fraction: Float,
    color: Color,
    modifier: Modifier,
    centerColor: Color?,
    centerAlpha: Float,
    gradient: List<Color>?,
    gradientAbsolute: Boolean,
    strokeRatio: Float,
    trackColor: Color?,
    intro: State<Float>?,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val base = centerColor ?: colors.glass
    val fill = trackColor ?: base.copy(alpha = base.alpha * centerAlpha)
    val track = colors.track
    // Low keeps the value change (one short draw-only ease) but no loops: no more jumps.
    val shown = rememberAnimatedFraction(fraction)
    Box(
        modifier.drawBehind {
            val sweep = 360f * shown.value * (intro?.value ?: 1f)
            val stroke = size.minDimension * strokeRatio
            val diameter = size.minDimension - stroke * 1.8f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arc = Size(diameter, diameter)
            drawCircle(fill, radius = diameter / 2f - stroke * 0.55f)
            drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (sweep > 0.5f) {
                val list = gradient?.takeIf { it.size >= 2 }
                val stroked = Stroke(stroke, cap = StrokeCap.Round)
                if (list != null) {
                    val span = if (gradientAbsolute) 1f else (sweep / 360f).coerceIn(0.02f, 1f)
                    val stops = list.mapIndexed { i, c -> (span * i / list.lastIndex) to c }.toMutableList()
                    if (span < 1f) stops.add(1f to list.last())
                    rotate(-90f) {
                        drawArc(Brush.sweepGradient(*stops.toTypedArray(), center = center), 0f, sweep, false, topLeft, arc, style = stroked)
                    }
                } else {
                    drawArc(color, -90f, sweep, false, topLeft, arc, style = stroked)
                }
            }
        },
        contentAlignment = Alignment.Center,
        content = content,
    )
}
