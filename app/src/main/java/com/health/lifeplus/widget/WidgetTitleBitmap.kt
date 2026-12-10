package com.health.lifeplus.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.ui.theme.titleLook

/**
 * The app's page-title style (sunset gradient letters, contrast outline, soft glow and a short
 * gradient underline) drawn into a bitmap, because widgets cannot paint gradient text.
 */
object WidgetTitleBitmap {

    class Rendered(val bitmap: Bitmap, val widthDp: Float, val heightDp: Float)

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Rendered>()

    /** Same as [renderNew], cached: the widget redraws often (bar animations) with the same title. */
    fun render(
        context: Context,
        text: String,
        environment: AppEnvironment,
        textSp: Float = 14f,
        maxWidthDp: Float = 200f,
    ): Rendered {
        val m = context.resources.displayMetrics
        val key = "$text|$environment|$textSp|$maxWidthDp|${m.density}|${m.scaledDensity}"
        return cache[key]?.takeIf { !it.bitmap.isRecycled }
            ?: renderNew(context, text, environment, textSp, maxWidthDp).also { cache[key] = it }
    }

    fun renderNew(
        context: Context,
        text: String,
        environment: AppEnvironment,
        textSp: Float = 14f,
        maxWidthDp: Float = 200f,
    ): Rendered {
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        val look = titleLook(environment, environment.usesDarkTheme)
        val typeface = runCatching { ResourcesCompat.getFont(context, R.font.poppins_bold) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD

        var sizePx = textSp * metrics.scaledDensity
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = sizePx
            letterSpacing = 0.01f
        }
        // Shrink a long title until it fits, like the in-app title does.
        val maxWidthPx = maxWidthDp * density
        while (fill.measureText(text) > maxWidthPx && sizePx > 10f * density) {
            sizePx -= density
            fill.textSize = sizePx
        }

        val pad = 3f * density
        val underlineGap = 2f * density
        val underlineH = 3f * density
        val fm = fill.fontMetrics
        val textW = fill.measureText(text)
        val textH = fm.descent - fm.ascent
        val w = (textW + pad * 2f).toInt().coerceAtLeast(1)
        val h = (textH + pad * 2f + underlineGap + underlineH).toInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val x = pad
        val baseline = pad - fm.ascent

        val stroke = Paint(fill).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
            strokeJoin = Paint.Join.ROUND
            color = look.outline.toArgb()
            setShadowLayer(3f * density, 0f, 1f * density, look.glow.toArgb())
        }
        canvas.drawText(text, x, baseline, stroke)

        val colors = look.colors.map { it.toArgb() }.toIntArray()
        fill.shader = LinearGradient(x, 0f, x + textW, textH * 0.4f, colors, null, Shader.TileMode.MIRROR)
        canvas.drawText(text, x, baseline, fill)

        val lineTop = baseline + fm.descent + underlineGap - 2f * density
        val lineW = 30f * density
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                x, 0f, x + lineW, 0f,
                intArrayOf(colors[1], colors[2], colors[2] and 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(x, lineTop, x + lineW, lineTop + underlineH), underlineH / 2f, underlineH / 2f, line)

        return Rendered(bitmap, w / density, h / density)
    }
}
