package com.health.lifeplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun Modifier.glassSurface(
    corner: Dp = 28.dp,
    fill: Brush? = null,
): Modifier {
    val colors = LocalLifePlusColors.current
    val shape = RoundedCornerShape(corner)
    val dark = colors.ink.red + colors.ink.green + colors.ink.blue > 2.1f
    val glassFill = fill ?: if (dark) {
        Brush.verticalGradient(
            0.00f to colors.glass.copy(alpha = 0.94f),
            0.42f to colors.skyTop.copy(alpha = 0.82f),
            1.00f to colors.skyBottom.copy(alpha = 0.90f),
        )
    } else {
        Brush.verticalGradient(
            0.00f to Color(0xF2FFFFFF),
            0.38f to Color(0xD9FFFFFF),
            0.78f to Color(0xC2FFF1E0),
            1.00f to Color(0xB8FFE4C8),
        )
    }
    val highlight = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
    val rim = colors.sun.copy(alpha = if (dark) 0.28f else 0.42f)
    val rimSoft = colors.sunGlow
    return this
        .clip(shape)
        .background(glassFill)
        .drawWithContent {
            drawContent()
            val radius = CornerRadius(corner.toPx(), corner.toPx())
            val inset = 1.2.dp.toPx()
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        highlight,
                        rimSoft,
                        rim.copy(alpha = if (dark) 0.10f else 0.18f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                cornerRadius = radius,
                style = Stroke(width = 2.4.dp.toPx()),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = if (dark) 0.10f else 0.38f),
                    0.42f to Color.White.copy(alpha = if (dark) 0.03f else 0.08f),
                    1.00f to Color.Transparent,
                ),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height * 0.46f),
                cornerRadius = CornerRadius(corner.toPx() * 0.85f, corner.toPx() * 0.85f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = if (dark) 0.12f else 0.45f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(corner.toPx() - inset, corner.toPx() - inset),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        .border(width = 1.dp, color = colors.glassBorder.copy(alpha = if (dark) 0.55f else 0.75f), shape = shape)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    padding: PaddingValues = PaddingValues(horizontal = 28.dp, vertical = 22.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .glassSurface(corner)
            .padding(padding),
    ) {
        content()
    }
}
