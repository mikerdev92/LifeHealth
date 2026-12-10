package com.health.lifeplus.widget

import android.content.Context
import android.graphics.Bitmap
import com.health.lifeplus.domain.HabitIcons
import com.health.lifeplus.ui.components.brandIconRes
import kotlin.math.min

/**
 * Widget layouts and the numbers they share with the Widget Designer preview.
 *
 * Android launchers allow free resizing, so the widget picks one of three designed
 * layouts from its real size and scales that layout to fit. Every text is single-line,
 * so no size (even an odd one a launcher allows) can make the UI overlap or wrap.
 *  - SMALL  (2×2): one habit tile.
 *  - MEDIUM (4×2): today's goal progress for the habits chosen in the designer.
 *  - LARGE  (4×4): header plus a scrolling list of all chosen habits.
 */
object WidgetGeometry {
    const val PAD_DP = 12f
    const val LOGO_DP = 48f
    const val DIVIDER_GAP_TOP_DP = 7f
    const val DIVIDER_DP = 2f
    const val DIVIDER_GAP_BOTTOM_DP = 8f
    const val ROW_GAP_DP = 12f

    /** Narrower than this cannot hold the 4-column layouts. */
    private const val WIDE_MIN_DP = 200f

    /** 4×2 when the widget is clearly wider than tall. */
    private const val MEDIUM_MAX_ASPECT = 0.75f

    fun bucket(widthDp: Float, heightDp: Float): WidgetLayoutSize = when {
        widthDp < WIDE_MIN_DP -> WidgetLayoutSize.SMALL
        heightDp < WIDE_MIN_DP || heightDp < widthDp * MEDIUM_MAX_ASPECT -> WidgetLayoutSize.MEDIUM
        else -> WidgetLayoutSize.LARGE
    }

    /** Designer preview size for a layout, as a fraction of the available width. */
    fun previewSize(size: WidgetLayoutSize, availableWidthDp: Float): Pair<Float, Float> = when (size) {
        WidgetLayoutSize.SMALL -> min(availableWidthDp * 0.52f, 190f).let { it to it }
        WidgetLayoutSize.MEDIUM -> availableWidthDp to availableWidthDp * 0.5f
        WidgetLayoutSize.LARGE -> availableWidthDp to availableWidthDp
    }

    fun rowInnerDp(widgetWidthDp: Float): Float = (widgetWidthDp - PAD_DP * 2f).coerceAtLeast(120f)

    // --- 4×2 ---

    fun summaryRingDp(widthDp: Float, heightDp: Float): Float =
        min(heightDp - PAD_DP * 2f, widthDp * 0.42f).coerceAtLeast(56f)

    const val MEDIUM_ROW_GAP_DP = 6f

    fun mediumRowDp(heightDp: Float): Float = ((heightDp - PAD_DP * 2f) / 4.6f).coerceIn(18f, 30f)

    fun mediumRows(heightDp: Float): Int {
        val row = mediumRowDp(heightDp)
        val fit = ((heightDp - PAD_DP * 2f + MEDIUM_ROW_GAP_DP) / (row + MEDIUM_ROW_GAP_DP)).toInt()
        return fit.coerceIn(1, 4)
    }

    // --- 2×2 ---

    data class TileMetrics(
        val padDp: Float,
        val ringDp: Float,
        val iconDp: Float,
        val buttonDp: Float,
        val titleSp: Float,
        val valueSp: Float,
        val percentSp: Float,
    )

    /** Everything scales from the shorter side, so the tile fits any square-ish size. */
    fun tile(widthDp: Float, heightDp: Float): TileMetrics {
        val s = min(widthDp, heightDp).coerceAtLeast(60f)
        return TileMetrics(
            padDp = s * 0.085f,
            ringDp = s * 0.44f,
            iconDp = s * 0.44f * (1f - WidgetFx.TILE_ICON_INSET * 2f),
            buttonDp = s * 0.24f,
            titleSp = (s * 0.115f).coerceIn(9f, 18f),
            valueSp = (s * 0.095f).coerceIn(8f, 15f),
            percentSp = (s * 0.105f).coerceIn(9f, 16f),
        )
    }

    /** Built-in icons are sent as resource ids (no bitmap); only custom photos use a small bitmap. */
    fun iconRes(iconKey: String): Int? =
        if (HabitIcons.isCustomFileIcon(iconKey)) null else brandIconRes(iconKey)

    fun customIcon(context: Context, iconKey: String, sizeDp: Float): Bitmap? {
        if (!HabitIcons.isCustomFileIcon(iconKey)) return null
        val px = (sizeDp * context.resources.displayMetrics.density).toInt().coerceIn(24, 128)
        val source = HabitIcons.decodeBitmap(context, iconKey, px * 2) ?: return null
        return circleCrop(source, px)
    }

    /** Custom photos show as round orbs, like the Dashboard. */
    private fun circleCrop(source: Bitmap, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val side = min(source.width, source.height)
        val src = android.graphics.Rect(
            (source.width - side) / 2,
            (source.height - side) / 2,
            (source.width + side) / 2,
            (source.height + side) / 2,
        )
        val dst = android.graphics.RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawOval(dst, paint)
        paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, src, dst, paint)
        return out
    }
}

/** Today's goal completion over the habits chosen for the widget (same rule as the Dashboard). */
data class WidgetGoalSummary(val percent: Int, val metCount: Int, val totalCount: Int)

fun goalSummary(lines: List<WidgetItemLine>): WidgetGoalSummary {
    val goals = lines.filter { it.hasGoal }
    if (goals.isEmpty()) return WidgetGoalSummary(0, 0, 0)
    val fractions = goals.map { line ->
        when {
            line.aboveGoal -> 0f
            line.met == true -> 1f
            else -> ((line.percent ?: 0).coerceIn(0, 100)) / 100f
        }
    }
    val percent = (fractions.average() * 100.0).toInt().coerceIn(0, 100)
    return WidgetGoalSummary(
        percent = percent,
        metCount = goals.count { it.met == true && !it.aboveGoal },
        totalCount = goals.size,
    )
}
