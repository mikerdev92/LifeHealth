package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Shared popup entrance (profile switcher, confirmations, editors, ...).
 * [popupScrim] fades the dimmed backdrop in; [popupCard] springs the card up from
 * slightly smaller and lower, then sweeps one soft shine across it.
 * Values are read in the graphics/draw phase only. Reduced motion shows them at once.
 */
@Composable
fun Modifier.popupScrim(): Modifier {
    val motion = rememberMotionEnabled()
    val fade = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(220)) }
    return this.graphicsLayer { alpha = fade.value }
}

/** Place right where the card's own clip/glass starts, passing the same [shape]. */
@Composable
fun Modifier.popupCard(shape: Shape = RoundedCornerShape(24.dp)): Modifier {
    val motion = rememberMotionEnabled()
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    val shine = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        launch {
            enter.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
        }
        launch {
            kotlinx.coroutines.delay(160)
            shine.animateTo(1f, tween(900, easing = LinearEasing))
        }
    }
    return this
        .graphicsLayer {
            val e = enter.value
            val s = 0.82f + 0.18f * e
            scaleX = s
            scaleY = s
            alpha = e.coerceIn(0f, 1f)
            translationY = (1f - e) * 28f * density
            clip = true
            this.shape = shape
        }
        .drawWithContent {
            drawContent()
            val p = shine.value
            if (p <= 0f || p >= 1f) return@drawWithContent
            val band = size.width * 0.45f
            val x = -band + p * (size.width + band * 2f)
            rotate(degrees = 20f, pivot = Offset(size.width / 2f, size.height / 2f)) {
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.White.copy(alpha = 0.28f),
                        1f to Color.Transparent,
                        startX = x,
                        endX = x + band,
                    ),
                    topLeft = Offset(-size.width, -size.height),
                    size = androidx.compose.ui.geometry.Size(size.width * 3f, size.height * 3f),
                )
            }
        }
}
