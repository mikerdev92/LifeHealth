package com.health.lifeplus.widget

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/** Remembers which habit page each home-screen widget is showing. */
object WidgetPageStore {
    private const val PREFS = "lifehealth_widget_pages"
    private val memory = ConcurrentHashMap<Int, Int>()

    fun page(context: Context, appWidgetId: Int): Int {
        memory[appWidgetId]?.let { return it }
        val stored = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(key(appWidgetId), 0)
        memory[appWidgetId] = stored
        return stored
    }

    fun setPage(context: Context, appWidgetId: Int, page: Int) {
        val safe = page.coerceAtLeast(0)
        memory[appWidgetId] = safe
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(key(appWidgetId), safe)
            .apply()
    }

    fun move(context: Context, appWidgetId: Int, delta: Int, pageCount: Int): Int {
        if (pageCount <= 1) {
            setPage(context, appWidgetId, 0)
            return 0
        }
        val current = page(context, appWidgetId) % pageCount
        val next = ((current + delta) % pageCount + pageCount) % pageCount
        setPage(context, appWidgetId, next)
        return next
    }

    fun clear(context: Context, appWidgetId: Int) {
        memory.remove(appWidgetId)
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(key(appWidgetId))
            .apply()
    }

    private fun key(appWidgetId: Int) = "page_$appWidgetId"
}
