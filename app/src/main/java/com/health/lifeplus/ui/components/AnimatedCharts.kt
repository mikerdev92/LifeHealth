package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class ChartPoint(
    val label: String,
    val value: Float?,
    val valueLabel: String? = null,
)

@Composable
fun AnimatedBarChart(
    points: List<ChartPoint>,
    color: Color,
    modifier: Modifier = Modifier,
    goal: Float? = null,
    goalLabel: String? = null,
    onSelect: (Int?) -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    val ink = LocalLifePlusColors.current.ink
    val muted = LocalLifePlusColors.current.muted
    val track = LocalLifePlusColors.current.track
    val progress = remember { Animatable(0f) }
    LaunchedEffect(points, goal) {
        progress.snapTo(0f)
        if (motion) progress.animateTo(1f, tween(700, easing = EaseOutCubic))
        else progress.snapTo(1f)
    }
    val dataMax = points.mapNotNull { it.value }.maxOrNull() ?: 0f
    val top = niceCeiling(max(dataMax, goal ?: 0f).coerceAtLeast(1f))
    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .pointerInput(points) {
                detectTapGestures { offset ->
                    val plot = chartPlot(size.width.toFloat(), size.height.toFloat())
                    if (points.isEmpty()) return@detectTapGestures
                    val slot = plot.width / points.size
                    val index = ((offset.x - plot.left) / slot).toInt()
                    onSelect(index.takeIf { it in points.indices })
                }
            },
    ) {
        val plot = chartPlot(size.width, size.height)
        drawAxes(plot, ink.copy(alpha = 0.35f), muted, top, points, track)
        goal?.let { g ->
            val y = plot.top + plot.height * (1f - (g / top).coerceIn(0f, 1f))
            drawLine(
                color = Color(0xFF4CAF70),
                start = Offset(plot.left, y),
                end = Offset(plot.right, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
            )
            drawContext.canvas.nativeCanvas.drawText(
                goalLabel ?: "Goal",
                plot.right - 2.dp.toPx(),
                y - 4.dp.toPx(),
                android.graphics.Paint().apply {
                    this.color = android.graphics.Color.parseColor("#4CAF70")
                    textSize = 10.dp.toPx()
                    textAlign = android.graphics.Paint.Align.RIGHT
                    isAntiAlias = true
                },
            )
        }
        val slot = plot.width / max(points.size, 1)
        val barWidth = slot * 0.48f
        points.forEachIndexed { index, point ->
            val value = point.value ?: return@forEachIndexed
            val h = plot.height * (value / top).coerceIn(0f, 1f) * progress.value
            val left = plot.left + slot * index + (slot - barWidth) / 2f
            val topY = plot.bottom - h
            drawRoundRect(
                color = color,
                topLeft = Offset(left, topY),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
            val label = point.valueLabel ?: value.roundToInt().toString()
            drawContext.canvas.nativeCanvas.drawText(
                label,
                left + barWidth / 2f,
                plot.bottom + 14.dp.toPx(),
                android.graphics.Paint().apply {
                    this.color = muted.toArgbCompat()
                    textSize = 9.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                },
            )
        }
    }
}

@Composable
fun AnimatedLineChart(
    points: List<ChartPoint>,
    color: Color,
    modifier: Modifier = Modifier,
    goal: Float? = null,
    goalLabel: String? = null,
) {
    val motion = rememberMotionEnabled()
    val ink = LocalLifePlusColors.current.ink
    val muted = LocalLifePlusColors.current.muted
    val track = LocalLifePlusColors.current.track
    val progress = remember { Animatable(0f) }
    LaunchedEffect(points, goal) {
        progress.snapTo(0f)
        if (motion) progress.animateTo(1f, tween(800, easing = EaseOutCubic))
        else progress.snapTo(1f)
    }
    val dataMax = points.mapNotNull { it.value }.maxOrNull() ?: 0f
    val top = niceCeiling(max(dataMax, goal ?: 0f).coerceAtLeast(1f))
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val plot = chartPlot(size.width, size.height)
        drawAxes(plot, ink.copy(alpha = 0.35f), muted, top, points, track)
        goal?.let { g ->
            val y = plot.top + plot.height * (1f - (g / top).coerceIn(0f, 1f))
            drawLine(
                color = Color(0xFF4CAF70),
                start = Offset(plot.left, y),
                end = Offset(plot.right, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
            )
            drawContext.canvas.nativeCanvas.drawText(
                goalLabel ?: "Goal",
                plot.right - 2.dp.toPx(),
                y - 4.dp.toPx(),
                android.graphics.Paint().apply {
                    this.color = android.graphics.Color.parseColor("#4CAF70")
                    textSize = 10.dp.toPx()
                    textAlign = android.graphics.Paint.Align.RIGHT
                    isAntiAlias = true
                },
            )
        }
        val usable = points.mapIndexedNotNull { i, p -> p.value?.let { i to it } }
        if (usable.isEmpty()) return@Canvas
        val stepX = plot.width / max(points.size - 1, 1)
        fun pointAt(index: Int, value: Float): Offset {
            val x = plot.left + stepX * index
            val y = plot.top + plot.height * (1f - (value / top).coerceIn(0f, 1f) * progress.value)
            return Offset(x, y)
        }
        val fill = Path()
        val line = Path()
        usable.forEachIndexed { i, (index, value) ->
            val p = pointAt(index, value)
            if (i == 0) {
                line.moveTo(p.x, p.y)
                fill.moveTo(p.x, plot.bottom)
                fill.lineTo(p.x, p.y)
            } else {
                line.lineTo(p.x, p.y)
                fill.lineTo(p.x, p.y)
            }
        }
        usable.lastOrNull()?.let { (index, _) ->
            fill.lineTo(plot.left + stepX * index, plot.bottom)
            fill.close()
        }
        drawPath(fill, color = color.copy(alpha = 0.12f))
        drawPath(line, color = color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        usable.forEach { (index, value) ->
            val p = pointAt(index, value)
            drawCircle(Color.White, 4.dp.toPx(), p)
            drawCircle(color, 3.dp.toPx(), p)
            val label = points[index].valueLabel ?: value.roundToInt().toString()
            drawContext.canvas.nativeCanvas.drawText(
                label,
                p.x,
                plot.bottom + 14.dp.toPx(),
                android.graphics.Paint().apply {
                    this.color = muted.toArgbCompat()
                    textSize = 9.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                },
            )
        }
    }
}

@Composable
fun AnimatedDonutChart(
    slices: List<Pair<String, Float>>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val motion = rememberMotionEnabled()
    val muted = LocalLifePlusColors.current.muted
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        if (motion) progress.animateTo(1f, tween(700, easing = EaseOutCubic))
        else progress.snapTo(1f)
    }
    val total = slices.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(0.001f)
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val diameter = min(size.width, size.height) * 0.62f
        val left = (size.width - diameter) / 2f
        val top = 8.dp.toPx()
        var start = -90f
        slices.forEachIndexed { index, slice ->
            val sweep = 360f * (slice.second / total) * progress.value
            drawArc(
                color = colors[index % colors.size],
                startAngle = start,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = Offset(left, top),
                size = Size(diameter, diameter),
            )
            start += sweep
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = diameter * 0.28f,
            center = Offset(left + diameter / 2f, top + diameter / 2f),
        )
        var legendY = top + diameter + 18.dp.toPx()
        slices.forEachIndexed { index, slice ->
            val c = colors[index % colors.size]
            drawCircle(c, 4.dp.toPx(), Offset(left, legendY - 3.dp.toPx()))
            val pct = ((slice.second / total) * 100f).roundToInt()
            drawContext.canvas.nativeCanvas.drawText(
                "${slice.first}  $pct%",
                left + 12.dp.toPx(),
                legendY,
                android.graphics.Paint().apply {
                    this.color = muted.toArgbCompat()
                    textSize = 11.dp.toPx()
                    isAntiAlias = true
                },
            )
            legendY += 16.dp.toPx()
        }
    }
}

@Composable
fun AnimatedRadarChart(
    values: List<Pair<String, Float>>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val muted = LocalLifePlusColors.current.muted
    val track = LocalLifePlusColors.current.track
    val progress = remember { Animatable(0f) }
    val motion = rememberMotionEnabled()
    LaunchedEffect(values) {
        progress.snapTo(0f)
        if (motion) progress.animateTo(1f, tween(700, easing = EaseOutCubic))
        else progress.snapTo(1f)
    }
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val n = values.size.coerceAtLeast(3)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(size.width, size.height) * 0.36f
        fun point(i: Int, magnitude: Float): Offset {
            val angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / n
            return Offset(
                (cx + cos(angle) * radius * magnitude).toFloat(),
                (cy + sin(angle) * radius * magnitude).toFloat(),
            )
        }
        for (ring in 1..3) {
            val path = Path()
            repeat(n) { i ->
                val p = point(i, ring / 3f)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, color = track, style = Stroke(width = 1.dp.toPx()))
        }
        repeat(n) { i ->
            drawLine(track, Offset(cx, cy), point(i, 1f), 1.dp.toPx())
            val tip = point(i, 1.08f)
            drawContext.canvas.nativeCanvas.drawText(
                values.getOrNull(i)?.first?.take(6).orEmpty(),
                tip.x,
                tip.y,
                android.graphics.Paint().apply {
                    this.color = muted.toArgbCompat()
                    textSize = 9.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                },
            )
        }
        val data = Path()
        values.forEachIndexed { i, (_, value) ->
            val p = point(i, value.coerceIn(0f, 1.2f) * progress.value)
            if (i == 0) data.moveTo(p.x, p.y) else data.lineTo(p.x, p.y)
        }
        data.close()
        drawPath(data, color = color.copy(alpha = 0.18f))
        drawPath(data, color = color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

private data class PlotRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right get() = left + width
    val bottom get() = top + height
}

private fun chartPlot(width: Float, height: Float): PlotRect {
    val left = width * 0.10f
    val top = height * 0.08f
    val rightPad = width * 0.04f
    val bottomPad = height * 0.28f
    return PlotRect(left, top, width - left - rightPad, height - top - bottomPad)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAxes(
    plot: PlotRect,
    axis: Color,
    muted: Color,
    topValue: Float,
    points: List<ChartPoint>,
    grid: Color,
) {
    val ticks = 4
    for (i in 0..ticks) {
        val t = i / ticks.toFloat()
        val y = plot.bottom - plot.height * t
        drawLine(grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
        val label = formatAxis(topValue * t)
        drawContext.canvas.nativeCanvas.drawText(
            label,
            plot.left - 6.dp.toPx(),
            y + 3.dp.toPx(),
            android.graphics.Paint().apply {
                this.color = muted.toArgbCompat()
                textSize = 9.dp.toPx()
                textAlign = android.graphics.Paint.Align.RIGHT
                isAntiAlias = true
            },
        )
    }
    drawLine(axis, Offset(plot.left, plot.top), Offset(plot.left, plot.bottom), 1.5.dp.toPx())
    drawLine(axis, Offset(plot.left, plot.bottom), Offset(plot.right, plot.bottom), 1.5.dp.toPx())
    if (points.isEmpty()) return
    val slot = plot.width / points.size
    points.forEachIndexed { index, point ->
        val x = plot.left + slot * index + slot / 2f
        drawContext.canvas.nativeCanvas.drawText(
            point.label,
            x,
            plot.bottom + 26.dp.toPx(),
            android.graphics.Paint().apply {
                this.color = muted.toArgbCompat()
                textSize = 9.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            },
        )
    }
}

private fun niceCeiling(value: Float): Float {
    if (value <= 1f) return 1f
    val exp = kotlin.math.floor(kotlin.math.log10(value.toDouble())).toInt()
    val base = Math.pow(10.0, exp.toDouble()).toFloat()
    val norm = value / base
    val nice = when {
        norm <= 1f -> 1f
        norm <= 2f -> 2f
        norm <= 5f -> 5f
        else -> 10f
    }
    return nice * base
}

private fun formatAxis(value: Float): String =
    if (value >= 1000f) "${(value / 1000f).roundToInt()}k"
    else if (value == value.toInt().toFloat()) value.toInt().toString()
    else String.format("%.1f", value)

private fun Color.toArgbCompat(): Int {
    val a = (alpha * 255).roundToInt()
    val r = (red * 255).roundToInt()
    val g = (green * 255).roundToInt()
    val b = (blue * 255).roundToInt()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
