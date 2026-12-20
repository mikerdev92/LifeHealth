package com.health.lifeplus.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.health.lifeplus.R
import com.health.lifeplus.widget.WidgetFx

/**
 * Burning button background: the same gradient layers and timings as the home widget's
 * +/− buttons (widget_fire_*): a breathing outer glow, a rotating deep-red → gold sweep,
 * a counter-rotating hot spot and a pulsing core. The fire disk is [diameter]; the glow
 * reaches past it.
 *
 * Every button shares the same painted layers. They turn and pulse on the graphics layer only
 * (no recomposition), and only on High; otherwise the still fire is one plain drawing.
 */
@Composable
internal fun BoxScope.FireLayers(diameter: Dp) {
    val box = diameter / WidgetFx.FIRE_DISK
    if (!rememberAmbientMotion()) {
        StillFire(box)
        return
    }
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
    )
    val core = transition.loopFloat(
        WidgetFx.FIRE_CORE_MIN, 1f,
        infiniteRepeatable(tween(WidgetFx.FIRE_CORE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "core",
    )
    Layer(R.drawable.widget_fire_glow_shape, box) {
        scaleX = glow.value
        scaleY = glow.value
    }
    Layer(R.drawable.widget_fire_sweep_shape, box) { rotationZ = sweep.value }
    Layer(R.drawable.widget_fire_hot_shape, box) { rotationZ = hot.value }
    Layer(R.drawable.widget_fire_core_shape, box) {
        scaleX = core.value
        scaleY = core.value
    }
}

@Composable
private fun StillFire(box: Dp) {
    val glow = firePainter(R.drawable.widget_fire_glow_shape, box)
    val sweep = firePainter(R.drawable.widget_fire_sweep_shape, box)
    val hot = firePainter(R.drawable.widget_fire_hot_shape, box)
    val core = firePainter(R.drawable.widget_fire_core_shape, box)
    Box(
        Modifier.requiredSize(box).drawBehind {
            drawScaled(glow, 0.9f)
            drawScaled(sweep, 1f)
            drawScaled(hot, 1f)
            drawScaled(core, 0.8f)
        },
    )
}

private fun DrawScope.drawScaled(painter: Painter, scale: Float) {
    val drawn = size * scale
    translate((size.width - drawn.width) / 2f, (size.height - drawn.height) / 2f) {
        with(painter) { draw(drawn) }
    }
}

/** A fire button layer, painted once at the size of [box] and shared by every button that big. */
@Composable
internal fun firePainter(res: Int, box: Dp): Painter =
    vectorPainter(res, with(LocalDensity.current) { box.roundToPx() })

/** Glyph face (rim, gloss, +/−) drawn over [FireLayers]. */
@Composable
internal fun BoxScope.FireGlyph(plus: Boolean, diameter: Dp) {
    Image(
        painter = firePainter(
            if (plus) R.drawable.widget_fire_glyph_plus else R.drawable.widget_fire_glyph_minus,
            diameter / WidgetFx.FIRE_DISK,
        ),
        contentDescription = null,
        modifier = Modifier.requiredSize(diameter / WidgetFx.FIRE_DISK),
    )
}

@Composable
private fun Layer(res: Int, size: Dp, block: GraphicsLayerScope.() -> Unit) {
    Image(
        painter = firePainter(res, size),
        contentDescription = null,
        modifier = Modifier.requiredSize(size).graphicsLayer(block),
    )
}
