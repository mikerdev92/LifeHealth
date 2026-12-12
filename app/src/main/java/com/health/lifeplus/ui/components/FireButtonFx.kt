package com.health.lifeplus.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.health.lifeplus.R
import com.health.lifeplus.widget.WidgetFx

/**
 * Burning button background: the same gradient layers and timings as the home widget's
 * +/− buttons (widget_fire_*): a breathing outer glow, a rotating deep-red → gold sweep,
 * a counter-rotating hot spot and a pulsing core. Animations run on the graphics layer
 * only (no recomposition). The fire disk is [diameter]; the glow reaches past it.
 */
@Composable
internal fun BoxScope.FireLayers(diameter: Dp) {
    val motion = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "fireButton")
    val sweep = transition.loopFloat(
        0f, 360f, infiniteRepeatable(tween(WidgetFx.FIRE_SWEEP_MS, easing = LinearEasing)), label = "sweep",
    )
    val hot = transition.loopFloat(
        360f, 0f, infiniteRepeatable(tween(WidgetFx.FIRE_HOT_MS, easing = LinearEasing)), label = "hot",
    )
    val glow = transition.loopFloat(
        WidgetFx.FIRE_GLOW_MIN, 1f,
        infiniteRepeatable(tween(WidgetFx.FIRE_GLOW_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
        rest = 0.9f,
    )
    val core = transition.loopFloat(
        WidgetFx.FIRE_CORE_MIN, 1f,
        infiniteRepeatable(tween(WidgetFx.FIRE_CORE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "core",
        rest = 0.8f,
    )
    val box = diameter / WidgetFx.FIRE_DISK
    Layer(R.drawable.widget_fire_glow_shape, box) {
        val s = if (motion) glow.value else 0.9f
        scaleX = s
        scaleY = s
    }
    Layer(R.drawable.widget_fire_sweep_shape, box) { rotationZ = if (motion) sweep.value else 0f }
    Layer(R.drawable.widget_fire_hot_shape, box) { rotationZ = if (motion) hot.value else 0f }
    Layer(R.drawable.widget_fire_core_shape, box) {
        val s = if (motion) core.value else 0.8f
        scaleX = s
        scaleY = s
    }
}

/** Glyph face (rim, gloss, +/−) drawn over [FireLayers]. */
@Composable
internal fun BoxScope.FireGlyph(plus: Boolean, diameter: Dp) {
    Image(
        painter = painterResource(if (plus) R.drawable.widget_fire_glyph_plus else R.drawable.widget_fire_glyph_minus),
        contentDescription = null,
        modifier = Modifier.requiredSize(diameter / WidgetFx.FIRE_DISK),
    )
}

@Composable
private fun Layer(res: Int, size: Dp, block: GraphicsLayerScope.() -> Unit) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = Modifier.requiredSize(size).graphicsLayer(block),
    )
}
