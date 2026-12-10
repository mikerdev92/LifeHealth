package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Press feedback of a liquid glass button, after the AndroidLiquidGlass demo button:
 * while held the glass swells by about 4 dp, leans and stretches toward the finger,
 * and a soft light follows the touch. Springs back on release.
 *
 * It only watches touches (never consumes them), so the button's own click still works.
 * Values are read in layer / draw lambdas only, so pressing never recomposes.
 */
@Stable
class LiquidPress internal constructor(private val scope: CoroutineScope) {
    private val pressAnim = Animatable(0f)
    private val positionAnim = Animatable(Offset.Zero, Offset.VectorConverter)
    private var start = Offset.Zero

    /** 0 at rest, 1 fully pressed. */
    val progress: Float get() = pressAnim.value

    /** Finger position in the button (follows the finger, springs back after release). */
    val touch: Offset get() = positionAnim.value

    private val drag: Offset get() = positionAnim.value - start

    internal val input: Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            start = down.position
            scope.launch { positionAnim.snapTo(down.position) }
            scope.launch { pressAnim.animateTo(1f, PressSpring) }
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val at = change.position
                scope.launch { positionAnim.snapTo(at) }
            }
            scope.launch { pressAnim.animateTo(0f, PressSpring) }
            scope.launch { positionAnim.animateTo(start, spring(0.5f, 300f, Offset.VisibilityThreshold)) }
        }
    }

    internal fun applyLayer(scope: GraphicsLayerScope) = with(scope) {
        val p = progress
        if (size.minDimension <= 0f) return@with
        val grow = 1f + 4.dp.toPx() / size.height * p
        val d = drag
        val maxOffset = size.minDimension
        translationX = maxOffset * tanh(0.05f * d.x / maxOffset)
        translationY = maxOffset * tanh(0.05f * d.y / maxOffset)
        val maxStretch = 4.dp.toPx() / size.height
        val angle = atan2(d.y, d.x)
        val maxDim = size.maxDimension
        scaleX = grow + maxStretch * abs(cos(angle) * d.x / maxDim) * (size.width / size.height).coerceAtMost(1f)
        scaleY = grow + maxStretch * abs(sin(angle) * d.y / maxDim) * (size.height / size.width).coerceAtMost(1f)
    }

    /** Light under the content: an overall lift plus a glow centered on the finger. */
    internal fun drawHighlight(scope: DrawScope) = with(scope) {
        val p = progress
        if (p <= 0.001f) return@with
        drawRect(Color.White.copy(alpha = 0.08f * p), blendMode = BlendMode.Plus)
        val at = Offset(
            positionAnim.value.x.coerceIn(0f, size.width),
            positionAnim.value.y.coerceIn(0f, size.height),
        )
        val radius = size.minDimension * 1.5f
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.15f * p),
                0.5f to Color.White.copy(alpha = 0.15f * p),
                1f to Color.Transparent,
                center = at,
                radius = radius,
            ),
            blendMode = BlendMode.Plus,
        )
    }
}

private val PressSpring = spring(dampingRatio = 0.5f, stiffness = 300f, visibilityThreshold = 0.001f)

@Composable
fun rememberLiquidPress(): LiquidPress {
    val scope = rememberCoroutineScope()
    return remember(scope) { LiquidPress(scope) }
}
