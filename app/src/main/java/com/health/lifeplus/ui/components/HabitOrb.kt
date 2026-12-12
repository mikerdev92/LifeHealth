package com.health.lifeplus.ui.components

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.domain.HabitIcons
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
    val context = LocalContext.current
    val art = brandIconRes(iconKey)
    val customPainter = remember(iconKey) {
        HabitIcons.decodeBitmap(context, iconKey)?.asImageBitmap()?.let { BitmapPainter(it) }
    }
    if (com.health.lifeplus.ui.theme.LocalEffectsLevel.current == com.health.lifeplus.domain.EffectsLevel.LOW && (customPainter != null || art != null)) {
        // Low effects: one node paints the icon (no image child, gradient or graphics layer).
        val painter = customPainter ?: painterResource(art!!)
        val round = customPainter != null
        val dim = if (dimWhenUnselected && !selected) 0.55f else 1f
        Box(
            modifier
                .size(diameter)
                .drawBehind {
                    val s = size.minDimension * (if (dimWhenUnselected && !selected) 0.81f else 0.92f)
                    val off = Offset((size.width - s) / 2f, (size.height - s) / 2f)
                    if (round) {
                        val path = Path().apply { addOval(Rect(off, Size(s, s))) }
                        clipPath(path) { translate(off.x, off.y) { with(painter) { draw(Size(s, s), alpha = dim) } } }
                    } else {
                        translate(off.x, off.y) { with(painter) { draw(Size(s, s), alpha = dim) } }
                    }
                },
        )
        return
    }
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
        when {
            customPainter != null -> {
                // Match built-in circular icon assets: same diameter, circular crop.
                Image(
                    painter = customPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(diameter * 0.92f)
                        .clip(CircleShape),
                )
            }
            art == null -> {
                Box(
                    Modifier
                        .size(diameter)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(itemGradient(iconKey))),
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(iconKey, Color.White, Modifier.size(diameter * 0.5f))
                }
            }
            else -> {
                Image(
                    painter = painterResource(art),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(diameter * 0.92f),
                )
            }
        }
    }
}
