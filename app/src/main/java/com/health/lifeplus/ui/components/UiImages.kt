package com.health.lifeplus.ui.components

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import android.util.TypedValue
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import com.health.lifeplus.domain.HabitIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pictures shared by every screen, kept at about the size they are drawn.
 *
 * `painterResource` decodes a picture on the main thread each time a part is built, at full
 * size (icons are 512 px, backgrounds 1408 px), and Android may drop it as soon as the part
 * scrolls away. Here each picture is decoded once, small, and kept while there is room.
 */
internal object UiImages {
    private data class Key(val source: Any, val side: Int)

    /** Enough for the largest icon (72 dp) on a dense screen. */
    const val ICON_SIDE = 256

    /** Sizes in KB, at 4 bytes per pixel. */
    private val cache = object : LruCache<Key, ImageBitmap>(cacheKb()) {
        override fun sizeOf(key: Key, value: ImageBitmap): Int = (value.width * value.height / 256).coerceAtLeast(1)
    }

    /** Two at a time: decoding must not take every core from the screen. */
    private val decoder = Dispatchers.IO.limitedParallelism(2)

    /** At most 16 MB, less on phones that give the app little memory. */
    private fun cacheKb(): Int = (Runtime.getRuntime().maxMemory() / 1024 / 12).toInt().coerceIn(2_048, 16_384)

    fun isRaster(resources: Resources, @DrawableRes res: Int): Boolean {
        val value = TypedValue()
        resources.getValue(res, value, true)
        return value.string?.endsWith(".xml") != true
    }

    fun cached(source: Any, side: Int): ImageBitmap? = cache.get(Key(source, side))

    /** The photo or icon [res], no smaller than [side] px on its shorter side (if it is that big). */
    fun raster(resources: Resources, @DrawableRes res: Int, side: Int): ImageBitmap? =
        cached(res, side) ?: decodeSampled(resources, res, side)?.asImageBitmap()?.also { cache.put(Key(res, side), it) }

    /** The vector [res] painted once at [side] px, shared by every copy on screen. */
    fun vector(context: Context, @DrawableRes res: Int, side: Int): ImageBitmap {
        cached(res, side)?.let { return it }
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        ContextCompat.getDrawable(context, res)?.mutate()?.run {
            setBounds(0, 0, side, side)
            draw(Canvas(bitmap))
        }
        return bitmap.asImageBitmap().also { cache.put(Key(res, side), it) }
    }

    /** A habit's own photo icon (a `file:` key is never reused for another picture). */
    fun customIcon(context: Context, iconKey: String): ImageBitmap? =
        cached(iconKey, ICON_SIDE) ?: HabitIcons.decodeBitmap(context, iconKey)?.asImageBitmap()
            ?.also { cache.put(Key(iconKey, ICON_SIDE), it) }

    /** Decodes the icons of habits further down the page before they are scrolled to. */
    suspend fun warm(context: Context, iconKeys: Collection<String>) = withContext(decoder) {
        iconKeys.forEach { key ->
            if (HabitIcons.isCustomFileIcon(key)) {
                customIcon(context, key)
            } else {
                brandIconRes(key)
                    ?.takeIf { isRaster(context.resources, it) }
                    ?.let { raster(context.resources, it, ICON_SIDE) }
            }
        }
    }

    suspend fun rasterInBackground(resources: Resources, @DrawableRes res: Int, side: Int): ImageBitmap? =
        withContext(decoder) { raster(resources, res, side) }

    /** How many times smaller a picture can be decoded and still be at least [side] px short. */
    fun sampleFor(width: Int, height: Int, side: Int): Int {
        var sample = 1
        val shortest = minOf(width, height)
        while (side > 0 && shortest / (sample * 2) >= side) sample *= 2
        return sample
    }

    fun decodeSampled(resources: Resources, @DrawableRes res: Int, side: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            inScaled = false
        }
        BitmapFactory.decodeResource(resources, res, options)
        options.inSampleSize = sampleFor(options.outWidth, options.outHeight, side)
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeResource(resources, res, options)
    }
}

/** An icon or small artwork from the shared cache (vectors go through `painterResource`). */
@Composable
fun artPainter(@DrawableRes res: Int): Painter {
    val resources = LocalContext.current.resources
    val painter = remember(res, resources) {
        if (!UiImages.isRaster(resources, res)) return@remember null
        UiImages.raster(resources, res, UiImages.ICON_SIDE)?.let { BitmapPainter(it) }
    }
    return painter ?: painterResource(res)
}

/** The vector [res] from the shared cache, painted once at [sidePx]. */
@Composable
internal fun vectorPainter(@DrawableRes res: Int, sidePx: Int): Painter {
    val context = LocalContext.current
    return remember(res, sidePx, context) { BitmapPainter(UiImages.vector(context, res, sidePx.coerceAtLeast(1))) }
}

/**
 * The photo or icon [res] at about [side], decoded in the background. It holds its place while
 * it loads, so a row of pictures never holds up the page.
 */
@Composable
fun ThumbnailImage(
    @DrawableRes res: Int,
    side: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val resources = LocalContext.current.resources
    val sidePx = with(LocalDensity.current) { side.roundToPx() }
    val image by produceState(UiImages.cached(res, sidePx), res, sidePx, resources) {
        value = UiImages.rasterInBackground(resources, res, sidePx)
    }
    val ready = image
    if (ready != null) {
        Image(ready, contentDescription, modifier, contentScale = contentScale)
    } else {
        Box(modifier)
    }
}
