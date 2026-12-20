package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * Counts from 0 to [target] once per [replayKey]. Later updates snap to the new number.
 * A zero target does not play a long animation. Reduced motion snaps immediately.
 */
@Composable
fun CountUpText(
    target: Double,
    ready: Boolean,
    replayKey: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    color: Color? = null,
    format: (Double) -> String,
) {
    val motion = rememberMotionEnabled()
    if (!motion) {
        LifeText(text = format(if (ready) target else 0.0), style = style, muted = muted, color = color, modifier = modifier)
        return
    }
    var started by rememberSaveable(replayKey) { mutableStateOf(false) }
    val anim = remember(replayKey) { Animatable(if (started) target.toFloat() else 0f) }
    var pulse by remember(replayKey) { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pulse) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "countSettle",
    )
    LaunchedEffect(ready, target, replayKey, motion) {
        if (!ready) return@LaunchedEffect
        if (started) {
            anim.snapTo(target.toFloat())
            return@LaunchedEffect
        }
        started = true
        if (!motion || target == 0.0) {
            anim.snapTo(target.toFloat())
            return@LaunchedEffect
        }
        anim.snapTo(0f)
        val millis = (620 + abs(target).coerceAtMost(24.0) * 14).toInt().coerceAtMost(980)
        anim.animateTo(target.toFloat(), tween(durationMillis = millis, easing = EaseOutCubic))
        pulse = true
        delay(130)
        pulse = false
    }
    // Changes only when the written number does, not on every frame of the count.
    val write by rememberUpdatedState(format)
    val shown by remember(anim) { derivedStateOf { write(anim.value.toDouble()) } }
    val spoken = format(target)
    LifeText(
        text = shown,
        style = style,
        muted = muted,
        color = color,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = spoken },
    )
}
