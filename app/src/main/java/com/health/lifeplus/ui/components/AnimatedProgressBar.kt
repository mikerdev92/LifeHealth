package com.health.lifeplus.ui.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

private data class Particle(
    val vx: Float,
    val vy: Float,
    val size: Float,
    val tint: Color,
)

/**
 * Goal progress bar driven by [fillProgress] 0→1 (usually from [rememberSyncedProgress]), which
 * is read while drawing so the entrance only redraws the bar.
 * [fraction] changes (e.g. +/-) animate smoothly. Exact completion: shine + burst.
 * Over: gentle pulse. Not over: looping light-flow.
 */
@Composable
fun AnimatedProgressBar(
    fraction: Float,
    color: Color,
    mode: ProgressMode,
    fillProgress: State<Float>,
    replayKey: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    val motion = rememberMotionEnabled()
    val targetFill = fraction.coerceIn(0f, 1f)
    val introDone by remember(fillProgress) { derivedStateOf { fillProgress.value >= 0.995f } }
    if (!motion) {
        // No animations: one node paints the track and the fill (no canvas child or loops).
        val track = colors.track
        // Low effects: still eases between values (draw-only), just without the loops.
        val shown = rememberAnimatedFraction(targetFill, enabled = rememberSystemMotion() && introDone)
        Box(
            modifier
                .height(6.dp)
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(targetFill, 0f..1f) }
                .drawBehind {
                    val r = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(track, cornerRadius = r)
                    val fill = (shown.value * fillProgress.value.coerceIn(0f, 1f)).coerceIn(0f, 1f)
                    if (fill > 0.001f) drawRoundRect(color, size = Size(size.width * fill, size.height), cornerRadius = r)
                },
        )
        return
    }
    val fractionAnim = remember(replayKey) { Animatable(targetFill) }
    LaunchedEffect(targetFill, replayKey, motion) {
        if (!motion) {
            fractionAnim.snapTo(targetFill)
            return@LaunchedEffect
        }
        // Intro fill already scales 0→1; keep fraction in sync without fighting it.
        if (fillProgress.value < 0.995f) {
            fractionAnim.snapTo(targetFill)
            return@LaunchedEffect
        }
        // Spring keeps the current speed when a new value lands mid-flight (rapid − / +),
        // so the fill glides on instead of stopping and restarting.
        fractionAnim.animateTo(targetValue = targetFill, animationSpec = progressSpring(480))
    }
    val finished = introDone && targetFill > 0.001f
    var celebrateDone by rememberSaveable(replayKey) { mutableStateOf(false) }
    val shineAnim = remember(replayKey) { Animatable(0f) }
    val burstAnim = remember(replayKey) { Animatable(0f) }
    val particles = remember(replayKey) {
        List(12) { index ->
            val angle = (-60f + index * 11f) * (PI.toFloat() / 180f)
            Particle(
                vx = cos(angle) * (0.45f + Random.nextFloat() * 0.55f),
                vy = sin(angle) * (0.30f + Random.nextFloat() * 0.45f) - 0.40f,
                size = 1.5f + Random.nextFloat() * 1.7f,
                tint = listOf(color, Color.White, Color(0xFFFFE7B5))[index % 3],
            )
        }
    }

    LaunchedEffect(finished, mode, motion, replayKey) {
        if (!finished || celebrateDone || !motion) return@LaunchedEffect
        if (mode != ProgressMode.Exact || targetFill < 0.995f) return@LaunchedEffect
        celebrateDone = true
        shineAnim.snapTo(0f)
        burstAnim.snapTo(0f)
        launch {
            shineAnim.animateTo(1f, tween(780, easing = LinearEasing))
            shineAnim.snapTo(0f)
        }
        launch {
            burstAnim.animateTo(1f, tween(980, easing = LinearEasing))
            burstAnim.snapTo(0f)
        }
    }

    val infinite = rememberInfiniteTransition(label = "barLoop")
    // Looping states are read only inside the Canvas below: each frame just redraws the bar.
    val flow = infinite.loopFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lightFlow",
    )
    val pulse = infinite.loopFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "overPulse",
        rest = 1f,
    )

    Box(
        modifier
            .height(6.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(targetFill, 0f..1f)
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val fill = (fractionAnim.value * fillProgress.value.coerceIn(0f, 1f)).coerceIn(0f, 1f)
            val shine = shineAnim.value
            val burst = burstAnim.value
            val barTop = 0f
            val barHeight = size.height
            val radius = CornerRadius(barHeight / 2f, barHeight / 2f)
            val barOffset = Offset(0f, barTop)
            drawRoundRect(
                color = colors.track,
                topLeft = barOffset,
                size = Size(size.width, barHeight),
                cornerRadius = radius,
            )
            if (fill <= 0.001f) return@Canvas
            val fillWidth = size.width * fill
            val pulseAlpha = if (mode == ProgressMode.Over && motion && finished) pulse.value else 1f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        color.copy(alpha = 0.72f * pulseAlpha),
                        color.copy(alpha = pulseAlpha),
                        Color.White.copy(alpha = 0.78f * pulseAlpha),
                    ),
                    endX = fillWidth,
                ),
                topLeft = barOffset,
                size = Size(fillWidth, barHeight),
                cornerRadius = radius,
            )
            // Glossy highlight on the top half and the shine, both kept inside the rounded fill.
            val fillPath = Path().apply {
                addRoundRect(RoundRect(0f, barTop, fillWidth, barTop + barHeight, radius))
            }
            clipPath(fillPath) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                        startY = barTop,
                        endY = barTop + barHeight * 0.6f,
                    ),
                    topLeft = barOffset,
                    size = Size(fillWidth, barHeight * 0.6f),
                )
                if (motion && fillWidth > 6.dp.toPx()) {
                    // Light runs along the filled part in the first 70% of the loop, then rests.
                    val t = (flow.value / 0.7f).coerceAtMost(1f)
                    if (t < 1f) {
                        val band = (fillWidth * 0.35f).coerceIn(18.dp.toPx(), 70.dp.toPx())
                        val eased = FastOutSlowInEasing.transform(t)
                        val x = -band + (fillWidth + band) * eased
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.7f to Color.White.copy(alpha = 0.55f),
                                    0.85f to Color.White.copy(alpha = 0.95f),
                                    1f to Color.Transparent,
                                ),
                                startX = x,
                                endX = x + band,
                            ),
                            topLeft = barOffset,
                            size = Size(fillWidth, barHeight),
                        )
                    }
                }
            }
            if (shine in 0.001f..0.999f && fillWidth > 0f) {
                val band = fillWidth * 0.44f
                val x = -band + (fillWidth + band) * shine
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.78f),
                            1f to Color.Transparent,
                        ),
                        startX = x,
                        endX = x + band,
                    ),
                    topLeft = barOffset,
                    size = Size(fillWidth, barHeight),
                )
            }
            if (burst in 0.001f..0.999f) {
                val origin = Offset(fillWidth.coerceAtMost(size.width) - 2.dp.toPx(), size.height / 2f)
                particles.forEach { particle ->
                    val life = burst
                    val px = origin.x + particle.vx * life * size.width * 0.20f
                    val py = origin.y + particle.vy * life * size.height * 2.0f
                    val alpha = (1f - life).coerceIn(0f, 1f) * 0.85f
                    drawCircle(
                        color = particle.tint.copy(alpha = alpha),
                        radius = particle.size.dp.toPx() * (1f - life * 0.35f),
                        center = Offset(px, py),
                    )
                }
            }
        }
    }
}
