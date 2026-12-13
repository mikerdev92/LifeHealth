package com.health.lifeplus.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import android.os.Build
import android.util.TypedValue
import android.widget.RemoteViews
import com.health.lifeplus.R
import com.health.lifeplus.ui.theme.environmentBackgroundRes
import com.health.lifeplus.ui.theme.resolveLifePlusColors
import dagger.hilt.android.EntryPointAccessors
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WidgetPickerPreview {
    private const val PREVIEW_FILE = "widget_picker_preview.png"
    private const val PIN_PREVIEW_MAX_PX = 420

    suspend fun publish(context: Context) {
        val appContext = context.applicationContext
        val bitmap = previewBitmap(appContext)
        withContext(Dispatchers.IO) {
            appContext.openFileOutput(PREVIEW_FILE, Context.MODE_PRIVATE).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
        }
        publishToLauncher(appContext, viewsFor(appContext, bitmap))
    }

    /** The designed widget as a picture in RemoteViews (pin dialog and launcher picker). */
    suspend fun previewViews(context: Context, picture: Bitmap? = null): RemoteViews {
        val appContext = context.applicationContext
        // [picture]: the Widget Designer's live preview as shown, with every unsaved setting.
        val full = picture ?: previewBitmap(appContext)
        // The picture travels through Binder with the pin request (about 1 MB at most).
        val side = max(full.width, full.height)
        val small = if (side <= PIN_PREVIEW_MAX_PX) full else Bitmap.createScaledBitmap(
            full,
            (full.width * PIN_PREVIEW_MAX_PX / side).coerceAtLeast(1),
            (full.height * PIN_PREVIEW_MAX_PX / side).coerceAtLeast(1),
            true,
        )
        return viewsFor(appContext, small)
    }

    private suspend fun previewBitmap(context: Context): Bitmap {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val state = withContext(Dispatchers.IO) {
            entry.widgetRepository().renderState(WIDGET_DESIGNER_TEMPLATE_ID, preview = true)
        }
        return withContext(Dispatchers.Default) { renderBitmap(context, state) }
    }

    private fun viewsFor(context: Context, bitmap: Bitmap): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_preview).apply {
            setImageViewBitmap(R.id.widget_preview_image, bitmap)
        }

    private fun publishToLauncher(context: Context, views: RemoteViews) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, LifePlusWidgetReceiver::class.java)
        if (Build.VERSION.SDK_INT >= 35) {
            runCatching {
                manager.setWidgetPreview(
                    provider,
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                    views,
                )
            }
        }
        // Some launchers expose the same API early; try by reflection as a fallback.
        runCatching {
            val method = AppWidgetManager::class.java.getMethod(
                "setWidgetPreview",
                ComponentName::class.java,
                Int::class.javaPrimitiveType,
                RemoteViews::class.java,
            )
            method.invoke(
                manager,
                provider,
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                views,
            )
        }
    }

    fun renderBitmap(
        context: Context,
        state: WidgetRenderState,
        widthDpOverride: Float? = null,
        heightDpOverride: Float? = null,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        fun dp(value: Float): Float = value * density
        // Launcher picker image: the widget's 4×4 drop size.
        val widthDp = widthDpOverride ?: cellDp(4)
        val heightDp = heightDpOverride ?: cellDp(4)
        val width = (widthDp * density).roundToInt().coerceAtLeast(320)
        val height = (heightDp * density).roundToInt().coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgRes = environmentBackgroundRes(state.environment)
        val background = BitmapFactory.decodeResource(context.resources, bgRes)
        if (background != null) {
            val scale = max(width.toFloat() / background.width, height.toFloat() / background.height)
            val scaledW = background.width * scale
            val scaledH = background.height * scale
            val left = (width - scaledW) / 2f
            val top = (height - scaledH) / 2f
            canvas.drawBitmap(
                background,
                null,
                RectF(left, top, left + scaledW, top + scaledH),
                null,
            )
            background.recycle()
        } else {
            canvas.drawColor(0xFFE8F4FF.toInt())
        }

        val dark = state.environment.usesDarkTheme
        val veilAlpha = when (state.style) {
            WidgetSurfaceStyle.GLASS -> 0.28f
            WidgetSurfaceStyle.SOFT -> 0.46f
            WidgetSurfaceStyle.SOLID -> 0.78f
        } * (state.opacityPercent.coerceIn(40, 100) / 100f)
        val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            alpha = (veilAlpha * 255).roundToInt().coerceIn(0, 255)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), veilPaint)

        val ink = if (dark) 0xFFF7F4FF.toInt() else 0xFF241A14.toInt()
        val muted = if (dark) 0xB8F7F4FF.toInt() else 0xB8241A14.toInt()
        val theme = resolveLifePlusColors(state.environment.palette, dark)

        val pad = dp(12f)
        var y = pad

        val logoSize = dp(46f)
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.ic_app_logo)
        if (logo != null) {
            canvas.drawBitmap(logo, null, RectF(pad, y, pad + logoSize, y + logoSize), null)
            logo.recycle()
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = sp(context, 15f)
            isFakeBoldText = true
        }
        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = sp(context, 11f)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = sp(context, 13f)
        }

        val textLeft = pad + logoSize + dp(8f)
        val titleY = y + dp(18f)
        val emergencySize = dp(36f)
        val rightInset = if (state.emergencyEnabled) emergencySize + dp(8f) else 0f
        val fancyTitle = WidgetTitleBitmap.renderNew(context, com.health.lifeplus.data.text.AppText.string(context, R.string.app_name), state.environment)
        canvas.drawBitmap(fancyTitle.bitmap, textLeft - dp(3f), titleY - fancyTitle.bitmap.height + dp(7f), null)
        fancyTitle.bitmap.recycle()
        if (state.showDate) {
            val dateY = titleY + dp(18f)
            val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textSize = sp(context, 38f)
                letterSpacing = 0.02f
                setShadowLayer(dp(3f), 0f, dp(1f), 0x33000000)
            }
            val colonPaint = Paint(hourPaint).apply {
                textSize = sp(context, 32f)
                color = widgetClockAccent(state.environment, androidx.compose.ui.graphics.Color(ink)).toArgb()
                clearShadowLayer()
            }
            val minutePaint = Paint(hourPaint).apply {
                typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                color = (ink and 0x00FFFFFF) or (0xD1 shl 24)
            }
            val now = java.util.Date()
            val hh = java.text.SimpleDateFormat("HH", java.util.Locale.getDefault()).format(now)
            val mm = java.text.SimpleDateFormat("mm", java.util.Locale.getDefault()).format(now)
            val gap = dp(1f)
            val clockWidth = hourPaint.measureText(hh) + gap + colonPaint.measureText(":") + gap + minutePaint.measureText(mm)
            val clockX = (width - pad - rightInset - clockWidth).coerceAtLeast(textLeft)
            val clockY = y + logoSize / 2f - (hourPaint.descent() + hourPaint.ascent()) / 2f
            var cx = clockX
            canvas.drawText(hh, cx, clockY, hourPaint); cx += hourPaint.measureText(hh) + gap
            canvas.drawText(":", cx, clockY - dp(3f), colonPaint); cx += colonPaint.measureText(":") + gap
            canvas.drawText(mm, cx, clockY, minutePaint)
            val dateMax = (clockX - textLeft - dp(6f)).coerceAtLeast(0f)
            canvas.drawText(ellipsize(state.dateLabel, captionPaint, dateMax), textLeft, dateY, captionPaint)
        }
        if (state.emergencyEnabled) {
            val icon = BitmapFactory.decodeResource(context.resources, R.drawable.ic_emergency_call)
            if (icon != null) {
                val top = y + (logoSize - emergencySize) / 2f
                canvas.drawBitmap(
                    icon,
                    null,
                    RectF(width - pad - emergencySize, top, width - pad, top + emergencySize),
                    null,
                )
                if (!icon.isRecycled) icon.recycle()
            }
        }
        val lineY = y + logoSize + dp(8f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6E0B060.toInt()
            strokeWidth = dp(2f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(pad, lineY, width - pad, lineY, linePaint)

        y = lineY + dp(10f)

        // Today's tip (on the home widget this line slides; a picture shows its start).
        if (state.tip.isNotBlank()) {
            val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = sp(context, 12f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            y += dp(4f)
            canvas.drawText(ellipsize(state.tip, tipPaint, width - pad * 2f), pad, y - tipPaint.ascent(), tipPaint)
            y += tipPaint.descent() - tipPaint.ascent() + dp(8f)
        }

        val footer = 0f
        val lines = state.lines
        if (lines.isEmpty()) {
            canvas.drawText(com.health.lifeplus.data.text.AppText.string(context, R.string.quick_empty), pad, y + dp(16f), captionPaint)
        } else {
            val rowWidth = width - pad * 2f
            lines.forEachIndexed { index, line ->
                if (y + dp(52f) > height - pad - footer) return@forEachIndexed
                val rowHeight = WidgetDashboardChrome.drawRow(
                    context = context,
                    canvas = canvas,
                    line = line,
                    colors = theme,
                    left = pad,
                    top = y,
                    rowInnerWidthPx = rowWidth,
                    showProgress = state.showProgress,
                    showActions = state.showActions,
                )
                y += rowHeight
                if (index < lines.lastIndex) y += dp(12f)
            }
        }

        return bitmap
    }

    private fun cellDp(cells: Int): Float = (70 * cells - 30).toFloat()

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return if (end == 0) "" else text.substring(0, end) + ellipsis
    }

    private fun sp(context: Context, value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            value,
            context.resources.displayMetrics,
        )
}
