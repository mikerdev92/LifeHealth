package com.health.lifeplus.ui.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.health.lifeplus.ui.theme.LifePlusColors
import com.health.lifeplus.widget.WidgetBackgroundBitmap
import com.kyant.backdrop.Backdrop
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The sky behind the glass panels of a screen, already blurred.
 *
 * The sky does not move, so it is blurred once into a small picture ([bakeFrostedSky]) and each
 * panel just shows its piece of it. Blurring live instead costs every panel a blur on every
 * scrolled frame. Until the picture is ready, panels use the [live] sky and blur it themselves.
 */
@Stable
internal class FrostedSkyBackdrop(private val live: Backdrop) : Backdrop {
    var picture: ImageBitmap? by mutableStateOf(null)

    /** Where the sky is on screen, and how big. */
    var sky: LayoutCoordinates? by mutableStateOf(null)

    /** True when panels must not blur: the picture already is. */
    val ready: Boolean get() = picture != null

    override val isCoordinatesDependent: Boolean get() = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val image = picture
        if (image == null) {
            with(live) { drawBackdrop(density, coordinates, layerBlock) }
            return
        }
        val host = sky?.takeIf { it.isAttached } ?: return
        val at = positionIn(host, coordinates) ?: return
        translate(-at.x, -at.y) { drawImage(image, dstSize = host.size) }
    }
}

/**
 * A whole screen (sky and content) for the glass floating over it, such as the bottom bar.
 * The screen is recorded once per change and that one recording is both shown and refracted;
 * the library's own capture draws everything twice.
 */
@Stable
class ScreenBackdrop internal constructor(private val layer: GraphicsLayer) : Backdrop {
    private var screen: LayoutCoordinates? by mutableStateOf(null)

    override val isCoordinatesDependent: Boolean get() = true

    internal val capture: Modifier = Modifier
        .onGloballyPositioned { screen = it }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val host = screen?.takeIf { it.isAttached } ?: return
        val at = positionIn(host, coordinates) ?: return
        translate(-at.x, -at.y) { drawLayer(layer) }
    }
}

private fun positionIn(host: LayoutCoordinates, panel: LayoutCoordinates?): Offset? =
    panel?.takeIf { it.isAttached }?.let { host.localPositionOf(it, Offset.Zero) }

/** Saturation of the library's `vibrancy()` effect. */
private const val VIBRANCY = 1.5f

/** Three box passes of radius 1 blur like a gaussian of this many (small) pixels. */
private const val SMALL_SIGMA = 1.41f

/**
 * [SunsetSky] at [size] as glass shows it: blurred by [blurPx] and more vivid. It is made
 * small, since the blur removes the detail anyway: well under 1 MB, and quick to make.
 */
internal fun bakeFrostedSky(
    resources: Resources,
    @DrawableRes photo: Int,
    colors: LifePlusColors,
    size: IntSize,
    blurPx: Float,
): ImageBitmap? {
    if (size.width <= 0 || size.height <= 0) return null
    // Android's blur radius to gaussian sigma, then the scale at which that is SMALL_SIGMA.
    val sigma = blurPx * 0.57735f + 0.5f
    val shrink = (sigma / SMALL_SIGMA).coerceAtLeast(1f)
    val w = (size.width / shrink).roundToInt().coerceAtLeast(1)
    val h = (size.height / shrink).roundToInt().coerceAtLeast(1)
    val source = UiImages.decodeSampled(resources, photo, max(w, h)) ?: return null

    val sky = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sky)
    // ContentScale.Crop, top-centered, like the sky's own image.
    val scale = max(w.toFloat() / source.width, h.toFloat() / source.height)
    val left = (w - source.width * scale) / 2f
    val place = RectF(left, 0f, left + source.width * scale, source.height * scale)
    canvas.drawBitmap(source, null, place, Paint(Paint.FILTER_BITMAP_FLAG))
    source.recycle()
    val veil = skyVeil(colors)
    val veilPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            IntArray(veil.size) { veil[it].second.toArgb() },
            FloatArray(veil.size) { veil[it].first },
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), veilPaint)
    WidgetBackgroundBitmap.boxBlur(sky, radius = 1, passes = 3)

    val vivid = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val saturate = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(VIBRANCY) })
    Canvas(vivid).drawBitmap(sky, 0f, 0f, Paint().apply { colorFilter = saturate })
    sky.recycle()
    return vivid.asImageBitmap()
}
