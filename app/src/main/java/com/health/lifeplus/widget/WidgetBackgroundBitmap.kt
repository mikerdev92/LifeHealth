package com.health.lifeplus.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.ui.theme.environmentBackgroundRes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Builds a fresh background bitmap each tick so launchers cannot keep a stale
 * cached ImageProvider(@DrawableRes) across the 1s widget refresh.
 */
object WidgetBackgroundBitmap {
    @Volatile
    private var cachedRes: Int = 0

    @Volatile
    private var cachedBase: Bitmap? = null

    fun render(
        context: Context,
        environment: AppEnvironment,
        tickEpochMs: Long,
        targetWidthPx: Int = 0,
        targetHeightPx: Int = 0,
    ): Bitmap {
        val resId = environmentBackgroundRes(environment)
        val base = baseBitmap(context, resId)
        val width = if (targetWidthPx > 0) targetWidthPx else base.width
        val height = if (targetHeightPx > 0) targetHeightPx else base.height
        val out = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = max(width.toFloat() / base.width, height.toFloat() / base.height)
        val scaledW = base.width * scale
        val scaledH = base.height * scale
        val left = (width - scaledW) / 2f
        val top = (height - scaledH) / 2f
        canvas.drawBitmap(
            base,
            null,
            android.graphics.RectF(left, top, left + scaledW, top + scaledH),
            null,
        )

        // Soft moving sheen so the background visibly refreshes each second.
        val phase = ((tickEpochMs % 2_400L) / 2_400f)
        val travel = -0.25f + phase * 1.5f
        val band = width * 0.38f
        val centerX = width * travel
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                centerX - band,
                0f,
                centerX + band,
                height.toFloat(),
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(18, 255, 255, 255),
                    Color.argb(36, 255, 255, 255),
                    Color.argb(18, 255, 255, 255),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 0.5f, 0.65f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        val pulse = ((12 + 10 * sin(phase * 2.0 * PI)) / 2.0).roundToInt().coerceIn(0, 16)
        if (pulse > 0) {
            canvas.drawColor(Color.argb(pulse, 255, 255, 255))
        }
        // Tiny deterministic noise from the tick keeps RemoteViews from deduping frames.
        val spark = ((tickEpochMs / 1_000L) % width).toInt().coerceIn(0, width - 1)
        canvas.drawPoint(
            spark.toFloat(),
            (height * (0.5 + 0.2 * cos(phase * 2.0 * PI))).toFloat(),
            Paint().apply { color = Color.argb(1, 255, 255, 255) },
        )
        return out
    }

    private fun baseBitmap(context: Context, resId: Int): Bitmap {
        synchronized(this) {
            val existing = cachedBase
            if (cachedRes == resId && existing != null && !existing.isRecycled) {
                return existing
            }
            existing?.recycle()
            val decoded = BitmapFactory.decodeResource(context.resources, resId)
                ?: Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            cachedRes = resId
            cachedBase = decoded
            return decoded
        }
    }
}
