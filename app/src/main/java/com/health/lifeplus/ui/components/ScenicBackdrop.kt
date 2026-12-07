package com.health.lifeplus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun ScenicBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    Canvas(
        modifier = modifier.clearAndSetSemantics {},
    ) {
        val sunCenter = Offset(size.width * 0.74f, size.height * 0.2f)
        val sunRadius = size.minDimension * 0.14f
        drawCircle(
            color = colors.sunGlow,
            radius = sunRadius * 1.8f,
            center = sunCenter,
        )
        drawCircle(
            color = colors.sun,
            radius = sunRadius,
            center = sunCenter,
        )
        val ridge = Path().apply {
            moveTo(0f, size.height * 0.8f)
            quadraticTo(
                size.width * 0.32f,
                size.height * 0.64f,
                size.width * 0.58f,
                size.height * 0.76f,
            )
            quadraticTo(
                size.width * 0.82f,
                size.height * 0.86f,
                size.width,
                size.height * 0.7f,
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(ridge, colors.ridge.copy(alpha = 0.45f))
    }
}
