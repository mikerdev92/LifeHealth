package com.health.lifeplus.ui.components

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
    if (com.health.lifeplus.ui.theme.LocalEffectsLevel.current == com.health.lifeplus.domain.EffectsLevel.LOW) {
        LowIconButton(icon, contentDescription, onClick, iconTint, modifier, enabled, diameter, emphasis, artwork, fire)
        return
    }
    val motion = rememberMotionEnabled()
    val fireOn = fire != null && enabled
    val plain = artwork || fireOn
    val shape = CircleShape
    val warm = emphasis && !artwork
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val punch = remember { Animatable(1f) }
    val liquidPress = rememberLiquidPress()
    // Saved: the button does not pop in again each time its row is scrolled back.
    var appeared by rememberSaveable { mutableStateOf(!motion) }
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
    Box(
        modifier = modifier
            .size(diameter)
            .graphicsLayer {
                // Read here, so the entrance and press only move the button, never rebuild it.
                val scale = enter * press * punch.value
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) enterAlpha else enterAlpha * 0.4f
            }
            // Liquid glass lens button (Liquid-Glass-Android lens + press); fire and artwork
            // buttons keep their own look.
            .then(
                if (plain) {
                    Modifier
                } else {
                    Modifier.liquidButton(
                        shape,
                        accent = if (warm) Color(0xFFFFC56A) else null,
                        press = if (enabled) liquidPress else null,
                    )
                },
            )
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

/**
 * Low effects: the whole button is one node that paints itself (no image children, no
 * graphics layer, no entrance / press animation). Fire buttons paint the still fire
 * (sweep + core) and the +/− face in that one draw.
 */
@Composable
private fun LowIconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    iconTint: Color,
    modifier: Modifier,
    enabled: Boolean,
    diameter: Dp,
    emphasis: Boolean,
    artwork: Boolean,
    fire: FireGlyphKind?,
) {
    val fireOn = fire != null && enabled
    val sweep = if (fireOn) androidx.compose.ui.res.painterResource(com.health.lifeplus.R.drawable.widget_fire_sweep_shape) else null
    val core = if (fireOn) androidx.compose.ui.res.painterResource(com.health.lifeplus.R.drawable.widget_fire_core_shape) else null
    val glyph = if (fireOn) {
        androidx.compose.ui.res.painterResource(
            if (fire == FireGlyphKind.PLUS) com.health.lifeplus.R.drawable.widget_fire_glyph_plus else com.health.lifeplus.R.drawable.widget_fire_glyph_minus,
        )
    } else {
        null
    }
    val colors = com.health.lifeplus.ui.theme.LocalLifePlusColors.current
    val dark = colors.ink.red + colors.ink.green + colors.ink.blue > 2.1f
    val fill = when {
        emphasis && !artwork -> Color(0xFFFFC56A)
        dark -> Color(0xFF14101F).copy(alpha = 0.86f)
        else -> Color.White.copy(alpha = 0.80f)
    }
    val iconFilter = if (artwork) null else ColorFilter.tint(iconTint)
    Box(
        modifier
            .size(diameter)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                this.contentDescription = contentDescription
                if (!enabled) disabled()
            }
            .drawBehind {
                val alpha = if (enabled) 1f else 0.4f
                if (sweep != null && core != null && glyph != null) {
                    val box = size.width / com.health.lifeplus.widget.WidgetFx.FIRE_DISK
                    val off = (size.width - box) / 2f
                    translate(off, off) { with(sweep) { draw(Size(box, box)) } }
                    val c = box * 0.8f
                    translate((size.width - c) / 2f, (size.height - c) / 2f) { with(core) { draw(Size(c, c)) } }
                    translate(off, off) { with(glyph) { draw(Size(box, box)) } }
                } else {
                    if (!artwork) drawCircle(fill, alpha = alpha)
                    val s = size.width * (if (artwork) 0.96f else 0.58f)
                    translate((size.width - s) / 2f, (size.height - s) / 2f) {
                        with(icon) { draw(Size(s, s), alpha = alpha, colorFilter = iconFilter) }
                    }
                }
            },
    )
}

/** Which glyph a burning step button shows. */
enum class FireGlyphKind { PLUS, MINUS }
