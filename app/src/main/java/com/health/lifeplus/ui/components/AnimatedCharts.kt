package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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

private val ChartSlotWidth = 48.dp
private val ChartHeight = 150.dp
private val YAxisWidth = 36.dp
private const val VisibleSlotsBeforeScroll = 7

@Composable
fun AnimatedBarChart(
    points: List<ChartPoint>,
    color: Color,
    modifier: Modifier = Modifier,
    goal: Float? = null,
    goalLabel: String? = null,
) {
    ScrollableSeriesChart(
        points = points,
        color = color,
        goal = goal,
        goalLabel = goalLabel,
        modifier = modifier,
        mode = SeriesMode.BAR,
    )
}

@Composable
fun AnimatedLineChart(
    points: List<ChartPoint>,
    color: Color,
    modifier: Modifier = Modifier,
    goal: Float? = null,
    goalLabel: String? = null,
) {
    ScrollableSeriesChart(
        points = points,
        color = color,
        goal = goal,
        goalLabel = goalLabel,
        modifier = modifier,
        mode = SeriesMode.LINE,
    )
}

private enum class SeriesMode { BAR, LINE }

@Composable
private fun ScrollableSeriesChart(
    points: List<ChartPoint>,
    color: Color,
    goal: Float?,
    goalLabel: String?,
    mode: SeriesMode,
    modifier: Modifier = Modifier,
) {
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val motion = rememberMotionEnabled()
    val ink = LocalLifePlusColors.current.ink
    val muted = LocalLifePlusColors.current.muted
    val track = LocalLifePlusColors.current.track
    val progress = remember { Animatable(0f) }
    // Bars "plump" once they reach their value: overshoot a little, then wobble back.
    val plump = remember { Animatable(1f) }
    LaunchedEffect(points, goal) {
        progress.snapTo(0f)
        plump.snapTo(1f)
        if (motion) {
            progress.animateTo(1f, tween(700, easing = EaseOutCubic))
            if (mode == SeriesMode.BAR) {
                plump.animateTo(1.14f, tween(130, easing = EaseOutCubic))
                plump.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 280f))
            }
        } else {
            progress.snapTo(1f)
        }
    }
    val infinite = rememberInfiniteTransition(label = "chartShine")
    val shineRaw by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shine",
    )
    val shine = if (motion) shineRaw else 0f
    val dataMax = points.mapNotNull { it.value }.maxOrNull() ?: 0f
    val top = niceCeiling(max(dataMax, goal ?: 0f).coerceAtLeast(1f))
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(ChartHeight),
    ) {
        val plotViewportWidth = (maxWidth - YAxisWidth).coerceAtLeast(0.dp)
        val contentWidth = with(density) {
            val needed = ChartSlotWidth.toPx() * max(points.size, 1)
            max(plotViewportWidth.toPx(), needed).toDp()
        }
        val needsScroll = points.size > VisibleSlotsBeforeScroll
        val scroll = rememberScrollState()

        Canvas(Modifier.fillMaxSize()) {
            val yAxis = YAxisWidth.toPx()
            val plot = viewportPlot(size.width, size.height, yAxis)
            drawFixedFrame(plot, ink.copy(alpha = 0.35f), muted, top, track)
            goal?.let { g ->
                val y = plot.top + plot.height * (1f - (g / top).coerceIn(0f, 1f))
                drawLine(
                    color = Color(0xFF4CAF70),
                    start = Offset(plot.left, y),
                    end = Offset(plot.right, y),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                )
                // Goal label sits on the goal line (center of visible plot).
                drawContext.canvas.nativeCanvas.drawText(
                    goalLabel ?: com.health.lifeplus.domain.Labels.text("goal", "Goal"),
                    plot.left + plot.width * 0.5f,
                    y - 5.dp.toPx(),
                    android.graphics.Paint().apply {
                        this.color = android.graphics.Color.parseColor("#4CAF70")
                        textSize = 11.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = true
                        isAntiAlias = true
                    },
                )
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .padding(start = YAxisWidth)
                .then(if (needsScroll) Modifier.horizontalScroll(scroll) else Modifier),
        ) {
            Canvas(
                Modifier
                    .width(contentWidth)
                    .fillMaxHeight()
                    .pointerInput(points, selected, contentWidth, mode) {
                        detectTapGestures { offset ->
                            if (points.isEmpty()) return@detectTapGestures
                            val plot = seriesPlot(size.width.toFloat(), size.height.toFloat())
                            val index = when (mode) {
                                SeriesMode.BAR -> {
                                    val slot = plot.width / points.size
                                    ((offset.x - plot.left) / slot).toInt()
                                }
                                SeriesMode.LINE -> {
                                    val step = plot.width / max(points.size - 1, 1).toFloat()
                                    ((offset.x - plot.left) / step).roundToInt()
                                }
                            }.coerceIn(0, points.lastIndex)
                            val hit = index.takeIf { points[it].value != null }
                            selected = if (hit == selected) null else hit
                        }
                    },
            ) {
                val plot = seriesPlot(size.width, size.height)
                when (mode) {
                    SeriesMode.BAR -> drawBars(
                        points = points,
                        color = color,
                        top = top,
                        progress = progress.value,
                        plump = plump.value,
                        shine = shine,
                        selectedIndex = selected,
                        plot = plot,
                    )
                    SeriesMode.LINE -> drawLineSeries(
                        points = points,
                        color = color,
                        top = top,
                        progress = progress.value,
                        shine = shine,
                        selectedIndex = selected,
                        plot = plot,
                    )
                }
                drawXLabels(plot, points, muted)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBars(
    points: List<ChartPoint>,
    color: Color,
    top: Float,
    progress: Float,
    plump: Float = 1f,
    shine: Float,
    selectedIndex: Int?,
    plot: PlotRect,
) {
    val slot = plot.width / max(points.size, 1)
    val swell = (plump - 1f)
    val barWidth = (slot * 0.52f * (1f + swell * 2.2f)).coerceAtMost(slot * 0.9f)
    points.forEachIndexed { index, point ->
        val value = point.value ?: return@forEachIndexed
        val h = plot.height * (value / top).coerceIn(0f, 1f) * progress * (1f + swell * 0.6f)
        if (h <= 0.5f) return@forEachIndexed
        val left = plot.left + slot * index + (slot - barWidth) / 2f
        val topY = plot.bottom - h
        val selected = index == selectedIndex
        drawRoundRect(
            color = color,
            topLeft = Offset(left, topY),
            size = Size(barWidth, h),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        // Bottom-to-top shining light band.
        clipRect(left, topY, left + barWidth, plot.bottom) {
            val bandCenter = plot.bottom - h * shine
            val bandHalf = h * 0.22f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                    startY = bandCenter + bandHalf,
                    endY = bandCenter - bandHalf,
                ),
                topLeft = Offset(left, topY),
                size = Size(barWidth, h),
            )
        }
        if (selected) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(left, topY),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawValueBubble(
                text = point.valueLabel ?: formatAxis(value),
                x = left + barWidth / 2f,
                y = topY - 6.dp.toPx(),
                color = color,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLineSeries(
    points: List<ChartPoint>,
    color: Color,
    top: Float,
    progress: Float,
    shine: Float,
    selectedIndex: Int?,
    plot: PlotRect,
) {
    val usable = points.mapIndexedNotNull { i, p -> p.value?.let { i to it } }
    if (usable.isEmpty()) return
    val stepX = plot.width / max(points.size - 1, 1)
    fun pointAt(index: Int, value: Float): Offset {
        val x = plot.left + stepX * index
        val y = plot.top + plot.height * (1f - (value / top).coerceIn(0f, 1f) * progress)
        return Offset(x, y)
    }
    val line = Path()
    usable.forEachIndexed { i, (index, value) ->
        val p = pointAt(index, value)
        if (i == 0) line.moveTo(p.x, p.y) else line.lineTo(p.x, p.y)
    }
    drawPath(line, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    // Bottom-to-top light wash behind the line.
    val washTop = plot.bottom - plot.height * shine
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                color.copy(alpha = 0.18f),
                Color.Transparent,
            ),
            startY = washTop + plot.height * 0.18f,
            endY = washTop - plot.height * 0.18f,
        ),
        topLeft = Offset(plot.left, plot.top),
        size = Size(plot.width, plot.height),
    )
    // Bright traveling highlight along the line.
    if (usable.size >= 2) {
        val t = shine.coerceIn(0f, 1f) * (usable.lastIndex)
        val i0 = t.toInt().coerceIn(0, usable.lastIndex - 1)
        val i1 = (i0 + 1).coerceAtMost(usable.lastIndex)
        val frac = t - i0
        val a = pointAt(usable[i0].first, usable[i0].second)
        val b = pointAt(usable[i1].first, usable[i1].second)
        val glow = Offset(a.x + (b.x - a.x) * frac, a.y + (b.y - a.y) * frac)
        drawCircle(Color.White.copy(alpha = 0.9f), 7.dp.toPx(), glow)
        drawCircle(color, 4.dp.toPx(), glow)
    }
    usable.forEach { (index, value) ->
        val p = pointAt(index, value)
        val selected = index == selectedIndex
        drawCircle(Color.White, if (selected) 6.dp.toPx() else 4.dp.toPx(), p)
        drawCircle(color, if (selected) 4.5.dp.toPx() else 3.dp.toPx(), p)
        if (selected) {
            drawValueBubble(
                text = points[index].valueLabel ?: formatAxis(value),
                x = p.x,
                y = p.y - 8.dp.toPx(),
                color = color,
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
            color = Color.White,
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawValueBubble(
    text: String,
    x: Float,
    y: Float,
    color: Color,
) {
    val paint = android.graphics.Paint().apply {
        textSize = 11.dp.toPx()
        textAlign = android.graphics.Paint.Align.CENTER
        isFakeBoldText = true
        isAntiAlias = true
    }
    val width = paint.measureText(text) + 16.dp.toPx()
    val height = 22.dp.toPx()
    val left = (x - width / 2f).coerceIn(0f, size.width - width)
    val top = (y - height).coerceAtLeast(2.dp.toPx())
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText(
        text,
        left + width / 2f,
        top + height * 0.72f,
        paint,
    )
}

private data class PlotRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right get() = left + width
    val bottom get() = top + height
}

private fun viewportPlot(width: Float, height: Float, yAxis: Float): PlotRect {
    val top = height * 0.08f
    val bottomPad = height * 0.16f
    return PlotRect(yAxis, top, width - yAxis - 4f, height - top - bottomPad)
}

private fun seriesPlot(width: Float, height: Float): PlotRect {
    val top = height * 0.08f
    val bottomPad = height * 0.16f
    return PlotRect(0f, top, width, height - top - bottomPad)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFixedFrame(
    plot: PlotRect,
    axis: Color,
    muted: Color,
    topValue: Float,
    grid: Color,
) {
    val ticks = 4
    for (i in 0..ticks) {
        val t = i / ticks.toFloat()
        val y = plot.bottom - plot.height * t
        drawLine(grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
        drawContext.canvas.nativeCanvas.drawText(
            formatAxis(topValue * t),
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
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawXLabels(
    plot: PlotRect,
    points: List<ChartPoint>,
    muted: Color,
) {
    if (points.isEmpty()) return
    val slot = plot.width / points.size
    points.forEachIndexed { index, point ->
        val x = plot.left + slot * index + slot / 2f
        drawContext.canvas.nativeCanvas.drawText(
            point.label,
            x,
            plot.bottom + 16.dp.toPx(),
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
