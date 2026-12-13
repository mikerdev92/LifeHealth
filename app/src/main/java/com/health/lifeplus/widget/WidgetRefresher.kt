package com.health.lifeplus.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val widgetRefreshMutex = Mutex()
private val widgetRefreshQueued = AtomicBoolean(false)

fun hasPlacedLifePlusWidgets(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    val component = ComponentName(context, LifePlusWidgetReceiver::class.java)
    return manager.getAppWidgetIds(component).isNotEmpty()
}

suspend fun refreshLifePlusWidgets(context: Context) {
    refreshLifePlusWidgetsNow(context)
}

/**
 * Reloads every placed widget. Running Glance sessions reload through
 * [WidgetAnimStore.version] (one render, only if their data changed); only idle ones are
 * restarted with update. Forcing an update on a running session would render it again.
 */
suspend fun refreshLifePlusWidgetsNow(context: Context) {
    WidgetAnimStore.bump()
    widgetRefreshQueued.set(true)
    widgetRefreshMutex.withLock {
        if (!widgetRefreshQueued.compareAndSet(true, false)) return
        val appContext = context.applicationContext
        if (!hasPlacedLifePlusWidgets(appContext)) return
        val manager = GlanceAppWidgetManager(appContext)
        val idle = manager.getGlanceIds(LifePlusWidget::class.java).filter { glanceId ->
            val appWidgetId = runCatching { manager.getAppWidgetId(glanceId) }.getOrNull()
            appWidgetId == null || !WidgetAnimStore.isLive(appWidgetId)
        }
        if (idle.isEmpty()) return
        // Only asks Glance to start those sessions; no main-thread hop needed.
        withContext(Dispatchers.Default) {
            val widget = LifePlusWidget()
            idle.forEach { widget.update(appContext, it) }
        }
    }
}

/** Starts widgets that have no running session (a running one is patched directly). */
suspend fun startIdleLifePlusWidgets(context: Context) {
    val appContext = context.applicationContext
    if (!hasPlacedLifePlusWidgets(appContext)) return
    val manager = GlanceAppWidgetManager(appContext)
    val idle = manager.getGlanceIds(LifePlusWidget::class.java).filter { glanceId ->
        val appWidgetId = runCatching { manager.getAppWidgetId(glanceId) }.getOrNull()
        appWidgetId == null || !WidgetAnimStore.isLive(appWidgetId)
    }
    if (idle.isEmpty()) return
    withContext(Dispatchers.Default) {
        val widget = LifePlusWidget()
        idle.forEach { widget.update(appContext, it) }
    }
}
