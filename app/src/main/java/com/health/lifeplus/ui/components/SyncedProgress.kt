package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Shared 0→1 entrance progress for a [replayKey].
 * Number and bar should both multiply by this value so they stay in lockstep.
 * After the first run for a key, the value stays at 1 so later data updates snap.
 */
@Composable
fun rememberSyncedProgress(
    replayKey: String,
    ready: Boolean = true,
    durationMillis: Int = 820,
): Float {
    val motion = rememberMotionEnabled()
    // No animations (Low effects / system off): full from the first frame, so a part is
    // composed once instead of at 0 and again at 1.
    if (!motion) return if (ready) 1f else 0f
    val anim = remember(replayKey) { Animatable(0f) }
    var started by rememberSaveable(replayKey) { mutableStateOf(false) }
    LaunchedEffect(ready, replayKey, motion, durationMillis) {
        if (!ready) return@LaunchedEffect
        if (started) {
            anim.snapTo(1f)
            return@LaunchedEffect
        }
        started = true
        if (!motion) {
            anim.snapTo(1f)
            return@LaunchedEffect
        }
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMillis, easing = EaseOutCubic),
        )
    }
    return anim.value
}
