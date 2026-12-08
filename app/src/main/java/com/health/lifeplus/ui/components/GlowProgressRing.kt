package com.health.lifeplus.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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

@Composable
fun GlowProgressRing(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    centerColor: Color? = null,
    centerAlpha: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    val colors = LocalLifePlusColors.current
    val fill = (centerColor ?: colors.glass).copy(alpha = (centerColor ?: colors.glass).alpha * centerAlpha)
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (animate && motion) tween(durationMillis = 720) else snap(),
        label = "glowRing",
    )
    val shine by rememberInfiniteTransition(label = "ringShine").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringShineSweep",
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
            val stroke = size.minDimension * 0.085f
            val diameter = size.minDimension - stroke * 1.8f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arc = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = fill,
                radius = diameter / 2f - stroke * 0.55f,
                center = center,
            )
            drawArc(
                color = colors.track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (animated > 0.001f) {
                val sweep = 360f * animated
                drawArc(
                    color = color.copy(alpha = 0.28f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arc,
                    style = Stroke(width = stroke * 2.35f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arc,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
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
