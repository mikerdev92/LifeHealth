package com.health.lifeplus.ui.components

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import kotlinx.coroutines.launch

/**
 * Nav-bar + control: a liquid glass disk tinted with a soft accent gradient and a crisp
 * drawn plus. No rim, glow, pulse or sweep. Springs on press.
 */
@Composable
fun ShiningQuickAddButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 46.dp,
) {
    val colors = LocalLifePlusColors.current
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val punch = remember { Animatable(1f) }
    val liquidPress = rememberLiquidPress()
    val press by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "quickAddPress",
    )
    Box(
        modifier
            .size(diameter)
            .liquidButton(CircleShape, accent = colors.sun, press = liquidPress)
            .drawBehind {
                // Plus sign: two rounded white bars.
                val arm = size.minDimension * 0.22f
                val width = size.minDimension * 0.085f
                val c = Offset(size.width / 2f, size.height / 2f)
                drawLine(Color.White, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), width, StrokeCap.Round)
                drawLine(Color.White, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), width, StrokeCap.Round)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    if (motion) {
                        scope.launch {
                            punch.snapTo(0.84f)
                            punch.animateTo(
                                1f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    }
                    onClick()
                },
            )
            .semantics { this.contentDescription = contentDescription },
    )
}
