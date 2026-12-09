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
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.brandIconRes
import com.health.lifeplus.ui.theme.environmentBackgroundRes
import dagger.hilt.android.EntryPointAccessors
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WidgetPickerPreview {
    private const val PREVIEW_FILE = "widget_picker_preview.png"

    suspend fun publish(context: Context) {
        val appContext = context.applicationContext
        val entry = EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
        val state = withContext(Dispatchers.IO) {
            entry.widgetRepository().renderState(WIDGET_DESIGNER_TEMPLATE_ID)
        }
        val bitmap = withContext(Dispatchers.Default) {
            renderBitmap(appContext, state)
        }
        withContext(Dispatchers.IO) {
            appContext.openFileOutput(PREVIEW_FILE, Context.MODE_PRIVATE).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
        }
        val views = RemoteViews(appContext.packageName, R.layout.widget_preview).apply {
            setViewVisibility(R.id.widget_preview_fallback, android.view.View.GONE)
            setViewVisibility(R.id.widget_preview_image, android.view.View.VISIBLE)
            setImageViewBitmap(R.id.widget_preview_image, bitmap)
        }
        publishToLauncher(appContext, views)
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

    fun pinExtras(context: Context): Bundle? {
        val bitmap = loadSavedBitmap(context) ?: return null
        val views = RemoteViews(context.packageName, R.layout.widget_preview).apply {
            setViewVisibility(R.id.widget_preview_fallback, android.view.View.GONE)
            setViewVisibility(R.id.widget_preview_image, android.view.View.VISIBLE)
            setImageViewBitmap(R.id.widget_preview_image, bitmap)
        }
        return Bundle().apply {
            putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, views)
        }
    }

    fun loadSavedBitmap(context: Context): Bitmap? {
        val file = context.getFileStreamPath(PREVIEW_FILE)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun renderBitmap(context: Context, state: WidgetRenderState): Bitmap {
        val density = context.resources.displayMetrics.density
        fun dp(value: Float): Float = value * density
        val (widthDp, heightDp) = when (state.layoutSize) {
            WidgetLayoutSize.SMALL -> 180f to 180f
            WidgetLayoutSize.MEDIUM -> 220f to 260f
            WidgetLayoutSize.LARGE -> 240f to 320f
        }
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
        val accent = when (state.environment.palette) {
            com.health.lifeplus.data.preferences.LifePalette.SUNSET -> 0xFFE8A87C.toInt()
            com.health.lifeplus.data.preferences.LifePalette.TWILIGHT -> 0xFF9B8CDB.toInt()
            com.health.lifeplus.data.preferences.LifePalette.FOREST -> 0xFF6FAF8A.toInt()
            com.health.lifeplus.data.preferences.LifePalette.OCEAN -> 0xFF6BA3C9.toInt()
            com.health.lifeplus.data.preferences.LifePalette.AURORA -> 0xFF88C0D0.toInt()
        }

        val pad = dp(12f)
        var y = pad

        val logoSize = dp(46f)
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.ic_widget_logo)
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
        canvas.drawText(context.getString(R.string.app_name), textLeft, titleY, titlePaint)
        if (state.showDate) {
            canvas.drawText(state.dateLabel, textLeft, titleY + dp(16f), captionPaint)
            val timeWidth = valuePaint.measureText(state.timeLabel)
            canvas.drawText(state.timeLabel, width - pad - timeWidth, titleY, valuePaint)
        }

        y += logoSize + dp(10f)

        val pageSize = when (state.layoutSize) {
            WidgetLayoutSize.SMALL -> 2
            WidgetLayoutSize.MEDIUM -> 5
            WidgetLayoutSize.LARGE -> 8
        }
        val lines = state.lines.take(pageSize.coerceAtMost(4))
        if (lines.isEmpty()) {
            canvas.drawText(context.getString(R.string.quick_empty), pad, y + dp(16f), captionPaint)
        } else {
            val rowHeight = dp(if (state.showProgress) 58f else 46f)
            lines.forEach { line ->
                drawHabitRow(
                    context = context,
                    canvas = canvas,
                    line = line,
                    left = pad,
                    top = y,
                    width = width - pad * 2f,
                    rowHeight = rowHeight,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    showProgress = state.showProgress,
                    showActions = state.showActions,
                    density = density,
                )
                y += rowHeight + dp(4f)
            }
        }

        if (state.pageCount > 1) {
            val pageText = "${state.pageIndex + 1} / ${state.pageCount}"
            val pageWidth = captionPaint.measureText(pageText)
            canvas.drawText(pageText, (width - pageWidth) / 2f, height - pad, captionPaint)
        }

        return bitmap
    }

    private fun drawHabitRow(
        context: Context,
        canvas: Canvas,
        line: WidgetItemLine,
        left: Float,
        top: Float,
        width: Float,
        rowHeight: Float,
        ink: Int,
        muted: Int,
        accent: Int,
        showProgress: Boolean,
        showActions: Boolean,
        density: Float,
    ) {
        fun dp(value: Float) = value * density
        val iconSize = dp(36f)
        val customIcon = com.health.lifeplus.domain.HabitIcons.decodeBitmap(context, line.iconKey, 72)
        val iconRes = brandIconRes(line.iconKey)
        val icon = customIcon ?: iconRes?.let { BitmapFactory.decodeResource(context.resources, it) }
        if (icon != null) {
            canvas.drawBitmap(
                icon,
                null,
                RectF(left, top + dp(4f), left + iconSize, top + dp(4f) + iconSize),
                null,
            )
            icon.recycle()
        }

        val actionsWidth = if (showActions && line.canAdjust) dp(84f) else 0f
        val textLeft = left + iconSize + dp(8f)
        val textRight = left + width - actionsWidth
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = sp(context, 13f)
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = sp(context, 11f)
        }
        val title = ellipsize(line.title, titlePaint, textRight - textLeft)
        val detail = ellipsize(line.totalText, detailPaint, textRight - textLeft)
        canvas.drawText(title, textLeft, top + dp(18f), titlePaint)
        canvas.drawText(detail, textLeft, top + dp(34f), detailPaint)

        if (showProgress && line.percent != null) {
            val track = RectF(textLeft, top + dp(40f), textRight, top + dp(48f))
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                alpha = 40
            }
            canvas.drawRoundRect(track, dp(99f), dp(99f), trackPaint)
            val fillWidth = track.width() * (line.percent.coerceIn(0, 100) / 100f)
            if (fillWidth > 0f) {
                val fill = RectF(track.left, track.top, track.left + fillWidth, track.bottom)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                canvas.drawRoundRect(fill, dp(99f), dp(99f), fillPaint)
            }
        }

        if (showActions && line.canAdjust) {
            val btn = dp(32f)
            val cy = top + rowHeight / 2f
            val minusCx = left + width - dp(72f)
            val plusCx = left + width - dp(34f)
            val plate = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9FFFFFF.toInt() }
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textAlign = Paint.Align.CENTER
                textSize = sp(context, 18f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawCircle(minusCx, cy, btn / 2f, plate)
            canvas.drawCircle(plusCx, cy, btn / 2f, plate)
            canvas.drawText("−", minusCx, cy + dp(6f), label)
            canvas.drawText("+", plusCx, cy + dp(6f), label)
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.take(end) + ellipsis) > maxWidth) {
            end--
        }
        return text.take(end.coerceAtLeast(1)) + ellipsis
    }

    private fun sp(context: Context, value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            value,
            context.resources.displayMetrics,
        )
}
