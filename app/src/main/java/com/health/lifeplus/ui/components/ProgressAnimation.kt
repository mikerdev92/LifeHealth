package com.health.lifeplus.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Default time a progress bar or ring takes to reach a new value. */
const val PROGRESS_ANIM_MS = 560

/**
 * True unless the user turned animations off system-wide (reduced motion). Unlike
 * [rememberMotionEnabled] it ignores the Low effects level: a value change is one short,
 * draw-only animation, cheap on any phone, so bars and rings no longer jump on Low.
 */
@Composable
fun rememberSystemMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/**
 * A critically damped spring that settles in about [durationMillis]: no overshoot past the
 * goal, and when a new value arrives mid-flight it carries on from the current position AND
 * speed (a tween restarts from zero speed, which reads as a stutter on rapid − / + taps).
 */
fun progressSpring(durationMillis: Int = PROGRESS_ANIM_MS): SpringSpec<Float> {
    // Critically damped: settles to ~0.1 % after ≈ 7 / ω seconds.
    val omega = 7_000f / durationMillis.coerceAtLeast(60)
    return spring(dampingRatio = 1f, stiffness = omega * omega, visibilityThreshold = 0.0005f)
}

/**
 * [target] (0..1) eased smoothly in both directions. Read the returned state only inside a
 * draw lambda (Canvas, drawBehind, graphicsLayer): each frame then only redraws, with no
 * recomposition or relayout. Starts at [target] (no replay on first show); with [enabled]
 * off (reduced motion, or the caller wants a hard cut) it snaps.
 */
@Composable
fun rememberAnimatedFraction(
    target: Float,
    durationMillis: Int = PROGRESS_ANIM_MS,
    enabled: Boolean = rememberSystemMotion(),
): State<Float> {
    val goal = target.coerceIn(0f, 1f)
    val anim = remember { Animatable(goal) }
    LaunchedEffect(goal, enabled, durationMillis) {
        if (!enabled) anim.snapTo(goal) else anim.animateTo(goal, progressSpring(durationMillis))
    }
    return anim.asState()
}
