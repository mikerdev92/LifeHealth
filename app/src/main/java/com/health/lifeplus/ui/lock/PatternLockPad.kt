package com.health.lifeplus.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun PatternLockPad(
    minPoints: Int,
    resetToken: Int,
    onPatternComplete: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var path by remember(resetToken) { mutableStateOf(emptyList<Int>()) }
    var finger by remember(resetToken) { mutableStateOf<Offset?>(null) }
    val colors = LocalLifePlusColors.current
    val padSize = 280.dp
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LifeText(
            stringResource(R.string.lock_pattern_progress, path.size.coerceAtMost(9), minPoints),
            LifePlusType.caption,
            muted = true,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            Modifier
                .size(padSize)
                .glassSurface(20.dp)
                .pointerInput(resetToken, minPoints) {
                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val current = mutableListOf<Int>()
                        fun follow(position: Offset) {
                            addPatternHit(position, current, width, height)
                            path = current.toList()
                            finger = position
                        }
                        follow(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val done = current.toList()
                                finger = null
                                path = emptyList()
                                if (done.size >= minPoints) onPatternComplete(done)
                                break
                            }
                            change.historical.forEach { follow(it.position) }
                            follow(change.position)
                            change.consume()
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                fun center(index: Int): Offset {
                    val row = index / 3
                    val col = index % 3
                    return Offset((col + 0.5f) * cellW, (row + 0.5f) * cellH)
                }
                val dotRadius = minOf(cellW, cellH) * 0.12f
                val stroke = dotRadius * 0.85f
                if (path.size > 1) {
                    for (i in 0 until path.lastIndex) {
                        drawLine(
                            color = colors.sun.copy(alpha = 0.9f),
                            start = center(path[i]),
                            end = center(path[i + 1]),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                val tail = finger
                if (path.isNotEmpty() && tail != null) {
                    drawLine(
                        color = colors.sun.copy(alpha = 0.55f),
                        start = center(path.last()),
                        end = tail,
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                repeat(9) { index ->
                    val c = center(index)
                    val selected = index in path
                    drawCircle(
                        color = if (selected) colors.sun else colors.ink.copy(alpha = 0.35f),
                        radius = if (selected) dotRadius * 1.35f else dotRadius,
                        center = c,
                    )
                }
            }
        }
    }
}

private fun addPatternHit(position: Offset, path: MutableList<Int>, width: Float, height: Float) {
    val cellW = width / 3f
    val cellH = height / 3f
    val col = (position.x / cellW).toInt()
    val row = (position.y / cellH).toInt()
    if (col !in 0..2 || row !in 0..2) return
    val center = Offset((col + 0.5f) * cellW, (row + 0.5f) * cellH)
    val reach = minOf(cellW, cellH) * 0.46f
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
