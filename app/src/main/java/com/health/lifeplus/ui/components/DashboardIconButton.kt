package com.health.lifeplus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun DashboardIconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    container: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    entranceDelayMillis: Int = 0,
    diameter: Dp = 48.dp,
    emphasis: Boolean = false,
    artwork: Boolean = false,
    /** Burning gradient look for +/− step buttons (enabled only). Pass the plus/minus choice. */
    fire: FireGlyphKind? = null,
) {
    val motion = rememberMotionEnabled()
    val fireOn = fire != null && enabled
    val plain = artwork || fireOn
    val shape = CircleShape
    val warm = emphasis && !artwork
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val punch = remember { Animatable(1f) }
    var appeared by remember { mutableStateOf(!motion) }
    LaunchedEffect(motion) {
        if (motion) appeared = true
    }
    val enter by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.84f,
        animationSpec = tween(durationMillis = 420, delayMillis = entranceDelayMillis),
        label = "iconEnter",
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 280, delayMillis = entranceDelayMillis),
        label = "iconEnterAlpha",
    )
    val press by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 700f),
        label = "iconPress",
    )
    val tint by animateColorAsState(
        targetValue = if (pressed && enabled) lerp(iconTint, Color.White, 0.35f) else iconTint,
        animationSpec = tween(140),
        label = "iconTint",
    )
    val scale = enter * press * punch.value
    Box(
        modifier = modifier
            .size(diameter)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) enterAlpha else enterAlpha * 0.4f
            }
            .then(if (plain) Modifier else Modifier.clip(shape))
            .then(
                if (plain) {
                    Modifier
                } else if (warm) {
                    Modifier.background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFE7B5), Color(0xFFFFC56A), Color(0xFFE09030)),
                        ),
                    )
                } else {
                    Modifier.background(Color(0xFF2A201C))
                },
            )
            .then(
                if (plain) {
                    Modifier
                } else {
                    Modifier.border(
                        width = if (warm) 1.dp else 1.5.dp,
                        color = Color(0xFFFFC56A).copy(alpha = if (warm) 0.7f else 0.95f),
                        shape = shape,
                    )
                },
            )
            .drawBehind {
                if (!plain) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.45f),
                            0.55f to Color.White.copy(alpha = 0.05f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.34f, size.height * 0.26f),
                            radius = size.minDimension * 0.75f,
                        ),
                    )
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (motion) {
                        scope.launch {
                            punch.snapTo(0.82f)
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
            .semantics {
                this.contentDescription = contentDescription
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (fireOn) {
            FireLayers(diameter)
            FireGlyph(plus = fire == FireGlyphKind.PLUS, diameter = diameter)
        } else {
            Image(
                painter = icon,
                contentDescription = null,
                colorFilter = if (artwork) null else ColorFilter.tint(tint),
                modifier = Modifier.size(if (artwork) diameter * 0.96f else diameter * 0.58f),
            )
        }
    }
}

/** Which glyph a burning step button shows. */
enum class FireGlyphKind { PLUS, MINUS }
