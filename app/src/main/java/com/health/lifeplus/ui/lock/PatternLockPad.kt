package com.health.lifeplus.ui.lock

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.delay

private enum class PadFeedback { Idle, Drawing, Success, Error }

/** Colour used for a rejected pattern, readable on both light and dark skies. */
val PatternErrorColor = Color(0xFFE5484D)

/**
 * 3×3 pattern pad.
 *
 * [onPatternComplete] gets the finished pattern and returns true when it is accepted
 * (the trail flashes green) or false when it is not (the trail turns red, shakes and clears).
 * A pattern shorter than [minPoints] is rejected by the pad itself.
 */
@Composable
fun PatternLockPad(
    minPoints: Int,
    onPatternComplete: (List<Int>) -> Boolean,
    modifier: Modifier = Modifier,
    resetToken: Int = 0,
) {
    val colors = LocalLifePlusColors.current
    val haptics = LocalHapticFeedback.current
    val complete by rememberUpdatedState(onPatternComplete)
    var path by remember(resetToken) { mutableStateOf(emptyList<Int>()) }
    var finger by remember(resetToken) { mutableStateOf<Offset?>(null) }
    var feedback by remember(resetToken) { mutableStateOf(PadFeedback.Idle) }
    var tooShort by remember(resetToken) { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(round) {
        when (feedback) {
            PadFeedback.Error -> {
                shake.snapTo(0f)
                shake.animateTo(
                    0f,
                    keyframes {
                        durationMillis = 420
                        -18f at 60
                        16f at 130
                        -12f at 200
                        8f at 270
                        -4f at 340
                    },
                )
                delay(380)
                path = emptyList()
                feedback = PadFeedback.Idle
            }
            PadFeedback.Success -> {
                delay(420)
                path = emptyList()
                feedback = PadFeedback.Idle
            }
            else -> Unit
        }
    }

    val accent by animateColorAsState(
        targetValue = when (feedback) {
            PadFeedback.Error -> PatternErrorColor
            PadFeedback.Success -> colors.positive
            else -> colors.sun
        },
        animationSpec = tween(180),
        label = "patternAccent",
    )
    val dotScales: List<State<Float>> = List(9) { index ->
        animateFloatAsState(
            targetValue = if (index in path) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
            label = "patternDot$index",
        )
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PatternProgress(
            count = path.size,
            minPoints = minPoints,
            accent = accent,
            warn = tooShort,
        )
        Box(
            Modifier
                .padding(top = 10.dp)
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer { translationX = shake.value.dp.toPx() }
                .glassSurface(26.dp)
                .pointerInput(resetToken, minPoints) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (feedback == PadFeedback.Error || feedback == PadFeedback.Success) {
                            // Let the result animation finish before a new attempt.
                            return@awaitEachGesture
                        }
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        val current = mutableListOf<Int>()
                        feedback = PadFeedback.Drawing
                        tooShort = false
                        fun follow(position: Offset) {
                            val before = current.size
                            addPatternHit(position, current, width, height)
                            if (current.size != before) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                path = current.toList()
                            }
                            finger = position
                        }
                        follow(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.historical.forEach { follow(it.position) }
                            follow(change.position)
                            change.consume()
                        }
                        finger = null
                        val done = current.toList()
                        when {
                            done.isEmpty() -> feedback = PadFeedback.Idle
                            done.size < minPoints -> {
                                tooShort = true
                                feedback = PadFeedback.Error
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                round++
                            }
                            complete(done) -> {
                                feedback = PadFeedback.Success
                                round++
                            }
                            else -> {
                                feedback = PadFeedback.Error
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                round++
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                fun center(index: Int): Offset =
                    Offset((index % 3 + 0.5f) * cellW, (index / 3 + 0.5f) * cellH)
                val cell = minOf(cellW, cellH)
                val core = cell * 0.075f
                val ring = cell * 0.27f
                val stroke = cell * 0.075f

                // Trail: a soft glow under a crisp gradient line, through every dot to the finger.
                if (path.isNotEmpty()) {
                    val trail = Path().apply {
                        val first = center(path.first())
                        moveTo(first.x, first.y)
                        path.drop(1).forEach { val c = center(it); lineTo(c.x, c.y) }
                        finger?.let { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        trail,
                        color = accent.copy(alpha = 0.22f),
                        style = Stroke(width = stroke * 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        trail,
                        brush = Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.75f), accent),
                            start = center(path.first()),
                            end = finger?.let { Offset(it.x, it.y) } ?: center(path.last()),
                        ),
                        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                repeat(9) { index ->
                    val c = center(index)
                    val pop = dotScales[index].value
                    // Resting dot: a faint ring with a small core.
                    drawCircle(
                        color = colors.ink.copy(alpha = 0.10f),
                        radius = ring * 0.72f,
                        center = c,
                    )
                    drawCircle(
                        color = colors.ink.copy(alpha = 0.18f),
                        radius = ring * 0.72f,
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    if (pop > 0.01f) {
                        // Selected: a glowing halo and a ring that springs open.
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.45f * pop), Color.Transparent),
                                center = c,
                                radius = ring * 1.35f,
                            ),
                            radius = ring * 1.35f,
                            center = c,
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.22f),
                            radius = ring * pop,
                            center = c,
                        )
                        drawCircle(
                            color = accent,
                            radius = ring * pop,
                            center = c,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = if (pop > 0.01f) accent else colors.ink.copy(alpha = 0.55f),
                        radius = core * (1f + 0.6f * pop),
                        center = c,
                    )
                }
            }
        }
    }
}

/** Small pills that fill as dots are joined, so the minimum length is obvious at a glance. */
@Composable
private fun PatternProgress(count: Int, minPoints: Int, accent: Color, warn: Boolean) {
    val colors = LocalLifePlusColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .padding(top = 2.dp)
                .widthIn(max = 126.dp)
                .fillMaxWidth()
                .aspectRatio(126f / 6f),
        ) {
            val slot = size.width / 9f
            val h = size.height
            repeat(9) { i ->
                val on = i < count
                val needed = i < minPoints
                val w = slot * 0.82f
                drawRoundRect(
                    color = when {
                        on -> accent
                        needed -> colors.ink.copy(alpha = 0.28f)
                        else -> colors.ink.copy(alpha = 0.10f)
                    },
                    topLeft = Offset(i * slot + (slot - w) / 2f, 0f),
                    size = androidx.compose.ui.geometry.Size(w, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f),
                )
            }
        }
        LifeText(
            if (warn) {
                stringResource(R.string.lock_pattern_too_short, minPoints)
            } else {
                stringResource(R.string.lock_pattern_progress, count.coerceAtMost(9), minPoints)
            },
            LifePlusType.caption,
            muted = !warn,
            color = if (warn) PatternErrorColor else null,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

private fun addPatternHit(position: Offset, path: MutableList<Int>, width: Float, height: Float) {
    val cellW = width / 3f
    val cellH = height / 3f
    val col = (position.x / cellW).toInt()
    val row = (position.y / cellH).toInt()
    if (col !in 0..2 || row !in 0..2) return
    val center = Offset((col + 0.5f) * cellW, (row + 0.5f) * cellH)
    val reach = minOf(cellW, cellH) * 0.40f
    if (hypot(position.x - center.x, position.y - center.y) > reach) return
    val index = row * 3 + col
    if (index in path) return
    val previous = path.lastOrNull()
    if (previous != null) {
        skippedDot(previous, index)?.let { middle ->
            if (middle !in path) path.add(middle)
        }
    }
    if (index !in path) path.add(index)
}

private fun skippedDot(from: Int, to: Int): Int? {
    val rowDelta = to / 3 - from / 3
    val colDelta = to % 3 - from % 3
    if (rowDelta % 2 != 0 || colDelta % 2 != 0) return null
    if (abs(rowDelta) < 2 && abs(colDelta) < 2) return null
    return ((from / 3 + to / 3) / 2) * 3 + ((from % 3 + to % 3) / 2)
}
