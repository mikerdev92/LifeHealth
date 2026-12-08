package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlin.math.abs

enum class ProgressMode {
    Filling,
    Exact,
    Over,
}

fun progressMode(
    aboveGoal: Boolean,
    met: Boolean?,
    total: Double,
    goal: Double?,
): ProgressMode = when {
    aboveGoal -> ProgressMode.Over
    met == true && goal != null && total <= goal + 1e-6 -> ProgressMode.Exact
    else -> ProgressMode.Filling
}

/**
 * Shared 0→1 drive for count-up and bar fill. Plays once per [replayKey].
 */
@Composable
fun rememberProgressDrive(
    replayKey: String,
    ready: Boolean,
    durationMillis: Int = 920,
): Float {
    val motion = rememberMotionEnabled()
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
        anim.animateTo(1f, tween(durationMillis = durationMillis, easing = EaseOutCubic))
    }
    return anim.value
}

fun progressDurationFor(target: Double): Int =
    (620 + abs(target).coerceAtMost(24.0) * 14).toInt().coerceIn(520, 980)
