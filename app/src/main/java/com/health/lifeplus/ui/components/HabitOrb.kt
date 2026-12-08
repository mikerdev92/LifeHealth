package com.health.lifeplus.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.itemGradient

@Composable
fun HabitOrb(
    iconKey: String,
    tint: Color,
    modifier: Modifier = Modifier,
    diameter: Dp = 34.dp,
    selected: Boolean = false,
    dimWhenUnselected: Boolean = false,
) {
    val art = brandIconRes(iconKey)
    val pick by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(180),
        label = "habitPick",
    )
    val scale = if (dimWhenUnselected) 0.88f + 0.14f * pick else 1f
    val alpha = if (dimWhenUnselected) 0.55f + 0.45f * pick else 1f
    Box(
        modifier = modifier
            .size(diameter)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f + 0.22f * pick),
                        tint.copy(alpha = 0.10f + 0.16f * pick),
                        Color.Transparent,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (art == null) {
            Box(
                Modifier
                    .size(diameter)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(itemGradient(iconKey))),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(iconKey, Color.White, Modifier.size(diameter * 0.5f))
            }
        } else {
            Image(
                painter = painterResource(art),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(diameter * 0.92f),
            )
        }
    }
}
