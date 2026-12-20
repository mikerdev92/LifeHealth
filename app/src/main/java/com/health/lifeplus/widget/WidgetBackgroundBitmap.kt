package com.health.lifeplus.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.ui.theme.environmentBackgroundRes
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Scenic widget background, center-cropped to the widget size.
 * It is static: the same theme and size always give the same picture, so taps on the
 * widget never make the background flash or shift.
 */
object WidgetBackgroundBitmap {
    private data class Key(val resId: Int, val width: Int, val height: Int, val blur: Boolean, val lens: Boolean)

    @Volatile
    private var cachedRes: Int = 0

    @Volatile
    private var cachedBase: Bitmap? = null

    /** A few recent outputs (several widgets of different sizes, frosted tiles, preview). */
    private val cachedOut = object : LinkedHashMap<Key, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Bitmap>): Boolean = size > 6
    }

    fun render(
        context: Context,
        environment: AppEnvironment,
        targetWidthPx: Int = 0,
        targetHeightPx: Int = 0,
        frosted: Boolean = false,
        effects: com.health.lifeplus.domain.EffectsLevel = com.health.lifeplus.domain.EffectsLevel.HIGH,
    ): Bitmap {
        // Low: no blur; High only: the baked liquid-glass lens.
        val blur = frosted && effects != com.health.lifeplus.domain.EffectsLevel.LOW
        val lens = effects == com.health.lifeplus.domain.EffectsLevel.HIGH
        val resId = environmentBackgroundRes(environment)
        synchronized(this) {
            val base = baseBitmap(context, resId)
            val requestedW = if (targetWidthPx > 0) targetWidthPx else base.width
            val requestedH = if (targetHeightPx > 0) targetHeightPx else base.height
            val longest = max(requestedW, requestedH).coerceAtLeast(1)
            // Kept modest: Glance re-sends this picture with every widget redraw.
            val down = min(1f, OUT_SIDE / longest)
            val width = (requestedW * down).roundToInt().coerceAtLeast(1)
            val height = (requestedH * down).roundToInt().coerceAtLeast(1)
            val key = Key(resId, width, height, blur, lens)
            cachedOut[key]?.let { if (!it.isRecycled) return it }

            val out = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            val canvas = Canvas(out)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            if (blur) {
                // Frosted: blur a small copy properly, then scale it up smoothly.
                val fDown = min(1f, FROST_SIDE / longest)
                val fw = (requestedW * fDown).roundToInt().coerceAtLeast(1)
                val fh = (requestedH * fDown).roundToInt().coerceAtLeast(1)
                val small = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
                drawCropped(Canvas(small), base, fw, fh, paint)
                boxBlur(small, FROST_RADIUS, passes = 3)
                canvas.drawBitmap(small, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
                small.recycle()
            } else {
                drawCropped(canvas, base, width, height, paint)
            }
            // Liquid glass slab: lens bevel, dispersion and rim highlights, baked once.
            val unit = context.resources.displayMetrics.density * down
            if (lens) WidgetGlassLens.apply(out, cornerPx = WIDGET_CORNER_DP * unit, unit = unit)
            cachedOut[key] = out
            return out
        }
    }

    private const val OUT_SIDE = 480f
    private const val FROST_SIDE = 72f
    /** Matches the Glance cornerRadius of the widget (LifePlusWidget). */
    private const val WIDGET_CORNER_DP = 22f

    private fun drawCropped(canvas: Canvas, base: Bitmap, width: Int, height: Int, paint: android.graphics.Paint) {
        val scale = max(width.toFloat() / base.width, height.toFloat() / base.height)
        val scaledW = base.width * scale
        val scaledH = base.height * scale
        val left = (width - scaledW) / 2f
        val top = (height - scaledH) / 2f
        canvas.drawBitmap(base, null, RectF(left, top, left + scaledW, top + scaledH), paint)
    }
    private const val FROST_RADIUS = 4

    /** Three box-blur passes ≈ a gaussian blur; cheap on a 72px bitmap. */
    internal fun boxBlur(bitmap: Bitmap, radius: Int, passes: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(passes) {
            blurLine(src, tmp, w, h, radius, horizontal = true)
            blurLine(tmp, src, w, h, radius, horizontal = false)
        }
        bitmap.setPixels(src, 0, w, 0, 0, w, h)
    }

    private fun blurLine(input: IntArray, output: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        for (line in 0 until lines) {
            for (i in 0 until len) {
                var a = 0; var red = 0; var g = 0; var b = 0; var n = 0
                for (k in -r..r) {
                    val j = (i + k).coerceIn(0, len - 1)
                    val c = if (horizontal) input[line * w + j] else input[j * w + line]
                    a += c ushr 24; red += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                }
                val idx = if (horizontal) line * w + i else i * w + line
                output[idx] = ((a / n) shl 24) or ((red / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
    }

    private fun baseBitmap(context: Context, resId: Int): Bitmap {
        val existing = cachedBase
        if (cachedRes == resId && existing != null && !existing.isRecycled) {
            return existing
        }
        val decoded = BitmapFactory.decodeResource(context.resources, resId)
            ?: Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        cachedRes = resId
        cachedBase = decoded
        return decoded
    }
}
