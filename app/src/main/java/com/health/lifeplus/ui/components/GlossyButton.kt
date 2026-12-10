package com.health.lifeplus.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi

@Composable
fun glossyButtonInk(filled: Boolean): Color {
    val colors = LocalLifePlusColors.current
    return if (filled) colors.onSun else colors.ink
}

/** Frosted text button: translucent fill, luminous rim, sheen, and a spring press. */
@Composable
fun GlossyButtonSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    shape: Shape = RoundedCornerShape(if (compact) 16.dp else 24.dp),
    minHeight: Dp = if (compact) 32.dp else 46.dp,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = if (compact) 12.dp else 16.dp,
        vertical = if (compact) 6.dp else 10.dp,
    ),
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "glossPress",
    )
    val transition = rememberInfiniteTransition(label = "glossShine")
    val shine by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (filled) 2600 else 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "glossSweep",
    )
    // Read only while drawing, so the sweep redraws without recomposing the button.
    val sweep = { if (motion && enabled) shine else 0.2f }
    val accent = colors.sun
    val fill = if (filled) {
        Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = if (dark) 0.46f else 0.90f),
            0.42f to accent.copy(alpha = if (dark) 0.62f else 0.48f),
            1.00f to accent.copy(alpha = if (dark) 0.78f else 0.58f),
        )
    } else if (dark) {
        Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = 0.20f),
            1.00f to colors.glass.copy(alpha = 0.50f),
        )
    } else {
        Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = 0.74f),
            1.00f to Color.White.copy(alpha = 0.42f),
        )
    }
    val rim = Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.95f),
        0.50f to accent.copy(alpha = if (filled) 0.55f else 0.40f),
        1.00f to Color.White.copy(alpha = if (dark) 0.55f else 0.88f),
    )
    val sheenAlpha = if (filled) 0.48f else 0.28f
    val plate = shape

    Box(
        modifier
            .heightIn(min = minHeight)
            .graphicsLayer {
                scaleX = press
                scaleY = press
                alpha = if (enabled) 1f else 0.42f
                shadowElevation = if (filled && enabled) 6.dp.toPx() else 0f
                this.shape = plate
                clip = false
                ambientShadowColor = accent.copy(alpha = 0.16f)
                spotShadowColor = accent.copy(alpha = 0.12f)
            }
            .clip(plate)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .background(fill)
            .border(width = if (filled) 1.5.dp else 1.25.dp, brush = rim, shape = plate)
            .drawWithContent {
                val cap = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.White.copy(alpha = if (filled) 0.46f else 0.32f),
                        0.55f to Color.Transparent,
                    ),
                    size = Size(size.width, size.height * 0.52f),
                    cornerRadius = cap,
                )
                drawContent()
                val band = size.width * 0.36f
                val x = -band + (size.width + band * 2f) * sweep()
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = sheenAlpha * 0.2f),
                            Color.White.copy(alpha = sheenAlpha),
                            Color.White.copy(alpha = sheenAlpha * 0.2f),
                            Color.Transparent,
                        ),
                        start = Offset(x, 0f),
                        end = Offset(x + band, size.height),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
