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
    // Filled glass is accent over a dark tint in dark themes: light text reads there.
    return if (filled && !colors.isDarkUi()) colors.onSun else colors.ink
}

/** Liquid glass lens button (Liquid-Glass-Android look) with a liquid press; [filled] tints the glass. */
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
    val liquidPress = rememberLiquidPress()
    val press by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "glossPress",
    )
    val plate = shape

    Box(
        modifier
            .heightIn(min = minHeight)
            .graphicsLayer {
                scaleX = press
                scaleY = press
                alpha = if (enabled) 1f else 0.42f
            }
            .liquidButton(
                plate,
                accent = if (filled) colors.sun else null,
                press = if (enabled) liquidPress else null,
            )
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
