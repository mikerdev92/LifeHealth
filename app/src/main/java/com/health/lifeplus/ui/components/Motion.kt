package com.health.lifeplus.ui.components

import android.provider.Settings
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.ui.theme.LocalEffectsLevel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Animations at all: off when the system animation scale is 0 or effects are Low. */
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    val system = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }
    return system && LocalEffectsLevel.current != EffectsLevel.LOW
}

/**
 * Continuous effects (looping shine, pulse, flowing title, living background): only on High.
 * They redraw every frame, which is what slows older and low-memory phones.
 */
@Composable
fun rememberAmbientMotion(): Boolean =
    rememberMotionEnabled() && LocalEffectsLevel.current == EffectsLevel.HIGH

/**
 * [InfiniteTransition.animateFloat] that only runs when [enabled] (High effects by default).
 * Otherwise it holds [rest] and adds no animation, so the transition requests no frames.
 */
@Composable
fun InfiniteTransition.loopFloat(
    initialValue: Float,
    targetValue: Float,
    animationSpec: InfiniteRepeatableSpec<Float>,
    label: String = "FloatAnimation",
    rest: Float = initialValue,
    enabled: Boolean = rememberAmbientMotion(),
): State<Float> =
    if (enabled) {
        animateFloat(initialValue, targetValue, animationSpec, label)
    } else {
        remember(rest) { mutableFloatStateOf(rest) }
    }

@Composable
fun Modifier.riseIn(index: Int = 0): Modifier {
    val motion = rememberMotionEnabled()
    if (!motion) return this
    // Saved, so a part scrolled away and back is simply there instead of fading in again.
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = 460,
            delayMillis = index.coerceAtMost(10) * 42,
            easing = EaseOutCubic,
        ),
        label = "riseIn",
    )
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 22.dp.toPx()
        val settle = 0.94f + 0.06f * progress
        scaleX = settle
        scaleY = settle
    }
}
