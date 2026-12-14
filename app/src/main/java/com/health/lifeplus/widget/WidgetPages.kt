package com.health.lifeplus.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import kotlin.math.ceil
import kotlin.math.floor

/** 4×4 layout: header height (logo + divider) and one habit row plus its gap, in dp. */
internal const val HEADER_DP = 66f
internal const val ROW_PITCH_DP = 70f

/** The sliding "today" tip line: its height plus the gap under or above it, in dp. */
internal const val TIP_DP = 24f

/** Height of the ‹ 1 / 3 › pager under the habit rows, in dp. */
internal const val PAGER_DP = 34f

/**
 * Paging for the 4×4 widget when its habits do not all fit.
 *
 * Why pages and not a scrolling list: Glance routes every tap inside a scrolling widget list
 * through its invisible trampoline activity, which reads only the tap that created it. A
 * second tap arriving while it was still open (always the case when the first tap had to
 * start the app after it was closed) was dropped. Rows on a page are plain views: each − / +
 * is a direct broadcast, handled even while the app is still starting.
 *
 * The page is kept per placed widget so it survives the app being closed or killed.
 */
internal object WidgetPages {
    private const val PREFS = "widget_pages"

    data class Layout(val perPage: Int, val pageCount: Int) {
        val paged: Boolean get() = pageCount > 1
        fun clamp(page: Int): Int = page.coerceIn(0, pageCount - 1)
    }

    /**
     * How [count] habit rows split into pages for a 4×4 widget [heightDp] tall. One page when
     * they all fit; otherwise the pager takes a line and the rest is filled with whole rows.
     */
    fun layout(heightDp: Float, hasTip: Boolean, count: Int): Layout {
        val listDp = heightDp - WidgetGeometry.PAD_DP * 2f - HEADER_DP - (if (hasTip) TIP_DP else 0f)
        if (count <= 0 || count * ROW_PITCH_DP <= listDp) return Layout(count.coerceAtLeast(1), 1)
        val perPage = floor((listDp - PAGER_DP) / ROW_PITCH_DP).toInt().coerceAtLeast(1)
        return Layout(perPage, ceil(count / perPage.toFloat()).toInt())
    }

    fun get(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt(key(appWidgetId), 0)

    fun set(context: Context, appWidgetId: Int, page: Int) {
        prefs(context).edit().putInt(key(appWidgetId), page.coerceAtLeast(0)).apply()
    }

    fun clear(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(key(appWidgetId)).apply()
    }

    private fun key(appWidgetId: Int) = "page_$appWidgetId"
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** ‹ / › on the 4×4 widget: shows page [PAGE] (worked out by the drawn layout, wraps around). */
class WidgetPageAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val page = parameters[PAGE]?.toIntOrNull() ?: return
        val appContext = context.applicationContext
        val appWidgetId = runCatching { GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId) }.getOrNull() ?: return
        WidgetPages.set(appContext, appWidgetId, page)
        // A running session reloads (the page is part of its render state); an idle one starts.
        refreshLifePlusWidgetsNow(appContext)
    }

    companion object {
        val PAGE = ActionParameters.Key<String>("page")
    }
}
