package com.health.lifeplus.ui.components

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

/** Compact nav-bar + control with a soft plate, pulse, and shine sweep. */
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
    val press by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "quickAddPress",
    )
    val transition = rememberInfiniteTransition(label = "quickAddShine")
    // States are read only in the layer / draw lambdas below, so each frame just redraws
    // the button: no recomposition, no jank.
    val shine = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            // Sweep across in the first ~55%, then rest off the button before the next pass.
            animation = tween(durationMillis = 2_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "quickAddSweep",
    )
    val pulse = transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            // Eased so the breath slows into each turn instead of snapping direction.
            animation = tween(durationMillis = 1_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "quickAddPulse",
    )

    Box(
        modifier
            .size(diameter)
            .graphicsLayer {
                val scale = press * punch.value * (if (motion) pulse.value else 1f)
                scaleX = scale
                scaleY = scale
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF8EE),
                        colors.sun.copy(alpha = 0.88f),
                        Color(0xFFE8A04A),
                    ),
                ),
            )
            .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            .drawWithContent {
                drawContent()
                val band = size.width * 0.42f
                val sweep = if (motion) (shine.value / 0.55f).coerceAtMost(1f) else 0.3f
                if (sweep >= 1f) return@drawWithContent
                val x = -band + (size.width + band * 2f) * sweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.12f),
                            Color.White.copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        start = Offset(x - band / 2f, 0f),
                        end = Offset(x + band / 2f, size.height),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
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
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_art_plus),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(diameter * 0.78f),
        )
    }
}
