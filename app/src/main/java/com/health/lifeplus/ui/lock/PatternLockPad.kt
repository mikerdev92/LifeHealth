package com.health.lifeplus.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun PatternLockPad(
    minPoints: Int,
    resetToken: Int,
    onPatternComplete: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var path by remember(resetToken) { mutableStateOf(emptyList<Int>()) }
    val colors = LocalLifePlusColors.current
    val padSize = 280.dp
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LifeText(
            stringResource(R.string.lock_pattern_progress, path.size.coerceAtMost(minPoints), minPoints),
            LifePlusType.caption,
            muted = true,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            Modifier
                .size(padSize)
                .glassSurface(20.dp),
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
                if (path.size > 1) {
                    for (i in 0 until path.lastIndex) {
                        val a = center(path[i])
                        val b = center(path[i + 1])
                        drawLine(
                            color = colors.sun.copy(alpha = 0.85f),
                            start = a,
                            end = b,
                            strokeWidth = dotRadius * 0.9f,
                            cap = StrokeCap.Round,
                        )
                    }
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
            Column {
                repeat(3) { row ->
                    Row {
                        repeat(3) { col ->
                            val index = row * 3 + col
                            Box(
                                Modifier
                                    .size(padSize / 3)
                                    .clickable {
                                        if (index in path) return@clickable
                                        val next = path + index
                                        path = next
                                        if (next.size >= minPoints) {
                                            onPatternComplete(next)
                                            path = emptyList()
                                        }
                                    },
                            )
                        }
                    }
                }
            }
        }
        if (path.isNotEmpty()) {
            LifeText(
                stringResource(R.string.lock_clear),
                LifePlusType.section,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clickable { path = emptyList() },
            )
        }
    }
}