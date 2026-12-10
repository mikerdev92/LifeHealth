package com.health.lifeplus.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.health.lifeplus.R
import com.health.lifeplus.domain.HabitIcons
import com.health.lifeplus.domain.categoryDisplayTitle
import com.health.lifeplus.ui.components.brandIconRes
import com.health.lifeplus.ui.theme.LifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
import com.health.lifeplus.ui.theme.itemColor
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Draws Dashboard habit rows (Poppins sizes, 56dp orbs, 6dp sheen bar, glossy +/-)
 * into bitmaps Glance can show.
 */
object WidgetDashboardChrome {
    const val ICON_DP = 56f
    const val TEXT_PAD_DP = 10f
    const val STEP_GAP_DP = 14f
    const val RING_DP = 46f
    const val RING_GAP_DP = 8f
    val STEP_DIAMETER_DP: Float = (ICON_DP - STEP_GAP_DP) / 2f * 1.25f

    data class RowMetrics(
        val iconDp: Float,
        val textPadDp: Float,
        val stepGapDp: Float,
        val stepDp: Float,
        val ringDp: Float,
        val ringGapDp: Float,
        val textDp: Float,
        val titleSp: Float,
        val valueSp: Float,
        val showActions: Boolean,
        val showRing: Boolean,
    )

    /** Sizes that match the Dashboard on a wide widget, and shrink to fit a narrower one. */
    fun rowMetrics(rowInnerDp: Float, showActions: Boolean, showRing: Boolean): RowMetrics {
        var icon = ICON_DP
        var pad = TEXT_PAD_DP
        var step = STEP_DIAMETER_DP
        var stepGap = STEP_GAP_DP
        var ring = if (showRing) RING_DP else 0f
        var ringGap = if (showRing) RING_GAP_DP else 0f
        fun used(): Float {
            var width = icon + pad * 2f
            if (showActions) width += step * 2f + stepGap
            if (showRing) width += ring + ringGap
            return width
        }
        var guard = 0
        while (rowInnerDp - used() < 88f && guard < 14) {
            val factor = 0.9f
            icon *= factor
            pad *= factor
            step *= factor
            stepGap *= factor
            ring *= factor
            ringGap *= factor
            guard++
        }
        val fontScale = (icon / ICON_DP).coerceIn(0.78f, 1f)
        return RowMetrics(
            iconDp = icon,
            textPadDp = pad,
            stepGapDp = stepGap,
            stepDp = step,
            ringDp = ring,
            ringGapDp = ringGap,
            textDp = (rowInnerDp - used()).coerceAtLeast(28f),
            titleSp = 14f * fontScale,
            valueSp = 11f * fontScale,
            showActions = showActions,
            showRing = showRing && ring > 8f,
        )
    }

    private val sourceIcons = ConcurrentHashMap<String, Bitmap>()
    private val buttonCache = ConcurrentHashMap<String, Bitmap>()
    private val typefaces = ConcurrentHashMap<Int, Typeface>()

    fun textWidthDp(rowInnerWidthDp: Float, showActions: Boolean): Float {
        val buttons = if (showActions) STEP_DIAMETER_DP * 2f + STEP_GAP_DP else 0f
        return (rowInnerWidthDp - ICON_DP - TEXT_PAD_DP * 2f - buttons).coerceAtLeast(48f)
    }

    fun labelColor(colors: LifePlusColors): Int =
        (if (colors.isDarkUi()) colors.sun else colors.ink).toArgb()

    fun categoryLabel(context: Context, category: String, color: Int, widthPx: Int): Bitmap {
        val paint = textPaint(context, R.font.poppins_medium, 14f, color)
        val line = sp(context, 19f)
        val topPad = dp(context, 4f)
        val height = (topPad + line).roundToInt().coerceAtLeast(1)
        val width = widthPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val shown = ellipsize(categoryDisplayTitle(category), paint, width.toFloat())
        canvas.drawText(shown, 0f, baselineIn(topPad, line, paint), paint)
        return bitmap
    }

    fun habitIcon(
        context: Context,
        iconKey: String,
        colorKey: String,
        aboveGoal: Boolean,
        sizeDp: Float = ICON_DP,
    ): Bitmap {
        val size = dp(context, sizeDp).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = size / 2f
        val cy = size / 2f
        // Static art: motion comes from the launcher-driven halo overlay (WidgetFx), not redraws.
        val alpha = 1f
        val tint = (if (aboveGoal) itemColor("coral") else itemColor(colorKey)).toArgb()
        canvas.save()
        val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy,
                size / 2f,
                intArrayOf(Color.White.copy(alpha = 0.28f).toArgb(), withAlpha(tint, 0.10f), 0x00000000),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        }
        canvas.drawCircle(cx, cy, size / 2f, wash)
        val art = sourceIcon(context, iconKey)
        val dest = size * 0.92f
        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        }
        if (art != null && HabitIcons.isCustomFileIcon(iconKey)) {
            val shader = android.graphics.BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = max(dest / art.width, dest / art.height)
            val matrix = android.graphics.Matrix()
            matrix.setScale(scale, scale)
            matrix.postTranslate(cx - art.width * scale / 2f, cy - art.height * scale / 2f)
            shader.setLocalMatrix(matrix)
            imagePaint.shader = shader
            canvas.drawCircle(cx, cy, dest / 2f, imagePaint)
        } else if (art != null) {
            val left = cx - dest / 2f
            val top = cy - dest / 2f
            canvas.drawBitmap(art, null, RectF(left, top, left + dest, top + dest), imagePaint)
        } else {
            imagePaint.color = tint
            canvas.drawCircle(cx, cy, dest / 2f, imagePaint)
        }
        canvas.restore()
        return bitmap
    }

    fun textColumn(
        context: Context,
        line: WidgetItemLine,
        colors: LifePlusColors,
        widthPx: Int,
        showProgress: Boolean,
        titleSp: Float = 14f,
        valueSp: Float = 11f,
        includeBar: Boolean = true,
    ): Bitmap {
        val width = widthPx.coerceAtLeast(1)
        val ink = colors.ink.toArgb()
        val muted = colors.muted.toArgb()
        val titlePaint = textPaint(context, R.font.poppins_medium, titleSp, ink)
        val valuePaint = textPaint(
            context,
            R.font.poppins_semibold,
            valueSp,
            if (line.hasData) ink else muted,
        )
        val titleLine = sp(context, titleSp * (19f / 14f))
        val valueLine = sp(context, valueSp * (15f / 11f))
        val barGap = dp(context, 5f)
        val barHeight = dp(context, 6f)
        val showBar = includeBar && showProgress && line.hasGoal
        val height = (titleLine + valueLine + if (showBar) barGap + barHeight else 0f)
            .roundToInt()
            .coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawText(
            ellipsize(line.title, titlePaint, width.toFloat()),
            0f,
            baselineIn(0f, titleLine, titlePaint),
            titlePaint,
        )
        canvas.drawText(
            ellipsize(line.totalText, valuePaint, width.toFloat()),
            0f,
            baselineIn(titleLine, valueLine, valuePaint),
            valuePaint,
        )
        if (showBar) {
            val top = titleLine + valueLine + barGap
            drawGoalBar(
                canvas = canvas,
                rect = RectF(0f, top, width.toFloat(), top + barHeight),
                fraction = line.barFraction,
                color = (if (line.aboveGoal) itemColor("coral") else itemColor(line.colorKey)).toArgb(),
                track = colors.track.toArgb(),
            )
        }
        return bitmap
    }

    /** Height of the goal bar drawn under the text, in dp. */
    const val BAR_DP = 6f
    const val BAR_GAP_DP = 5f

    /** The goal bar on its own, so the widget can lay the animated sheen exactly over its fill. */
    fun goalBar(context: Context, line: WidgetItemLine, colors: LifePlusColors, widthPx: Int): Bitmap {
        val width = widthPx.coerceAtLeast(1)
        val height = dp(context, BAR_DP).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        drawGoalBar(
            canvas = Canvas(bitmap),
            rect = RectF(0f, 0f, width.toFloat(), height.toFloat()),
            fraction = line.barFraction,
            color = (if (line.aboveGoal) itemColor("coral") else itemColor(line.colorKey)).toArgb(),
            track = colors.track.toArgb(),
        )
        return bitmap
    }

    fun stepButton(
        context: Context,
        plus: Boolean,
        enabled: Boolean,
        diameterDp: Float = STEP_DIAMETER_DP,
    ): Bitmap {
        val diameter = dp(context, diameterDp).roundToInt().coerceAtLeast(1)
        val key = "$plus:$enabled:$diameter"
        buttonCache[key]?.let { return it }
        val bitmap = Bitmap.createBitmap(diameter, diameter, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val layer = if (enabled) {
            -1
        } else {
            canvas.saveLayer(
                0f,
                0f,
                diameter.toFloat(),
                diameter.toFloat(),
                Paint().apply { alpha = (0.4f * 255f).roundToInt() },
            )
        }
        val cx = diameter / 2f
        val stroke = dp(context, if (plus) 1f else 1.5f)
        val radius = cx - stroke / 2f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (plus) {
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    diameter.toFloat(),
                    intArrayOf(0xFFFFE7B5.toInt(), 0xFFFFC56A.toInt(), 0xFFE09030.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            } else {
                null
            }
            if (!plus) color = 0xFF2A201C.toInt()
        }
        canvas.drawCircle(cx, cx, radius, fill)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = 0xFFFFC56A.toInt()
            alpha = if (plus) (0.7f * 255f).roundToInt() else (0.95f * 255f).roundToInt()
        }
        canvas.drawCircle(cx, cx, radius, border)
        val clip = Path().apply { addCircle(cx, cx, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                diameter * 0.34f,
                diameter * 0.26f,
                diameter * 0.75f,
                intArrayOf(0x73FFFFFF, 0x0DFFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cx, radius, highlight)
        canvas.restore()
        val glyph = diameter * 0.58f
        val thick = glyph * 0.22f
        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (plus) 0xFF3A261C.toInt() else 0xFFFFFFFF.toInt()
        }
        val bar = RectF(cx - glyph / 2f, cx - thick / 2f, cx + glyph / 2f, cx + thick / 2f)
        canvas.drawRoundRect(bar, thick / 2f, thick / 2f, glyphPaint)
        if (plus) {
            val upright = RectF(cx - thick / 2f, cx - glyph / 2f, cx + thick / 2f, cx + glyph / 2f)
            canvas.drawRoundRect(upright, thick / 2f, thick / 2f, glyphPaint)
        }
        if (layer >= 0) canvas.restoreToCount(layer)
        buttonCache[key] = bitmap
        return bitmap
    }

    /** Circular completion ring. Color is the habit color from the Dashboard palette. */
    fun percentRing(
        context: Context,
        line: WidgetItemLine,
        colors: LifePlusColors,
        diameterDp: Float = RING_DP,
    ): Bitmap {
        val size = dp(context, diameterDp).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val color = (if (line.aboveGoal) itemColor("coral") else itemColor(line.colorKey)).toArgb()
        val track = colors.track.toArgb()
        val stroke = size * 0.085f
        val inset = stroke * 0.9f
        val arc = RectF(inset, inset, size - inset, size - inset)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            this.color = track
        }
        canvas.drawArc(arc, -90f, 360f, false, trackPaint)
        val fill = line.barFraction.coerceIn(0f, 1f)
        if (fill > 0.001f) {
            val sweep = 360f * fill
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke * 2.35f
                strokeCap = Paint.Cap.ROUND
                this.color = withAlpha(color, 0.28f)
            }
            canvas.drawArc(arc, -90f, sweep, false, glow)
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                this.color = color
            }
            canvas.drawArc(arc, -90f, sweep, false, arcPaint)
        }
        val percent = (line.percent ?: 0).coerceAtLeast(0)
        val label = "$percent%"
        val textPaint = textPaint(
            context,
            R.font.poppins_semibold,
            (diameterDp * 0.24f).coerceIn(8f, 12f),
            colors.ink.toArgb(),
        )
        val textWidth = textPaint.measureText(label)
        val x = (size - textWidth) / 2f
        val y = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, x, y, textPaint)
        return bitmap
    }

    /** Paints one dashboard row and returns its height in pixels. */
    fun drawRow(
        context: Context,
        canvas: Canvas,
        line: WidgetItemLine,
        colors: LifePlusColors,
        left: Float,
        top: Float,
        rowInnerWidthPx: Float,
        showProgress: Boolean,
        showActions: Boolean,
    ): Float {
        val density = context.resources.displayMetrics.density
        val metrics = rowMetrics(
            rowInnerDp = rowInnerWidthPx / density,
            showActions = showActions && line.canAdjust,
            showRing = showProgress && line.hasGoal,
        )
        val icon = habitIcon(
            context,
            line.iconKey,
            line.colorKey,
            line.aboveGoal,
            metrics.iconDp,
        )
        canvas.drawBitmap(icon, left, top, null)
        val textWidthPx = (metrics.textDp * density).roundToInt().coerceAtLeast(1)
        val text = textColumn(
            context,
            line,
            colors,
            textWidthPx,
            showProgress,
            metrics.titleSp,
            metrics.valueSp,
        )
        val textLeft = left + icon.width + metrics.textPadDp * density
        val textTop = top + (icon.height - text.height) / 2f
        canvas.drawBitmap(text, textLeft, textTop, null)
        var cursor = left + rowInnerWidthPx
        if (metrics.showRing) {
            val ring = percentRing(context, line, colors, metrics.ringDp)
            cursor -= ring.width
            val ringTop = top + (icon.height - ring.height) / 2f
            canvas.drawBitmap(ring, cursor, ringTop, null)
            cursor -= metrics.ringGapDp * density
            ring.recycle()
        }
        if (metrics.showActions) {
            val minus = stepButton(context, plus = false, enabled = line.canDecrease, metrics.stepDp)
            val plus = stepButton(context, plus = true, enabled = line.canIncrease, metrics.stepDp)
            val gap = metrics.stepGapDp * density
            cursor -= plus.width
            val btnTop = top + (icon.height - plus.height) / 2f
            canvas.drawBitmap(plus, cursor, btnTop, null)
            cursor -= gap + minus.width
            canvas.drawBitmap(minus, cursor, btnTop, null)
        }
        icon.recycle()
        text.recycle()
        return maxOf(icon.height, if (metrics.showRing) (metrics.ringDp * density).roundToInt() else 0).toFloat()
    }

    private fun drawGoalBar(
        canvas: Canvas,
        rect: RectF,
        fraction: Float,
        color: Int,
        track: Int,
    ) {
        val radius = rect.height() / 2f
        val path = Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = track })
        val fill = fraction.coerceIn(0f, 1f)
        if (fill > 0.001f) {
            val fillRight = rect.left + rect.width() * fill
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left,
                    rect.centerY(),
                    fillRight,
                    rect.centerY(),
                    intArrayOf(
                        withAlpha(color, 0.72f),
                        color,
                        withAlpha(0xFFFFFFFF.toInt(), 0.78f),
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(rect.left, rect.top, fillRight, rect.bottom, fillPaint)
        }
        canvas.restore()
    }

    private fun sourceIcon(context: Context, iconKey: String): Bitmap? {
        sourceIcons[iconKey]?.let { return it }
        val custom = HabitIcons.decodeBitmap(context, iconKey, 256)
        if (custom != null) {
            sourceIcons[iconKey] = custom
            return custom
        }
        val res = brandIconRes(iconKey) ?: return null
        val drawable = ContextCompat.getDrawable(context, res) ?: return null
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))
        sourceIcons[iconKey] = bitmap
        return bitmap
    }

    private fun textPaint(context: Context, fontRes: Int, sizeSp: Float, color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = typefaces.getOrPut(fontRes) {
                ResourcesCompat.getFont(context, fontRes) ?: Typeface.DEFAULT
            }
            textSize = sp(context, sizeSp)
            this.color = color
        }

    private fun baselineIn(blockTop: Float, blockHeight: Float, paint: Paint): Float {
        val textHeight = paint.descent() - paint.ascent()
        return blockTop + (blockHeight - textHeight) / 2f - paint.ascent()
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.take(end) + ellipsis) > maxWidth) end--
        return text.take(end.coerceAtLeast(1)) + ellipsis
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        return (color and 0x00FFFFFF) or (a shl 24)
    }

    private fun dp(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    private fun sp(context: Context, value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            value,
            context.resources.displayMetrics,
        )
}
