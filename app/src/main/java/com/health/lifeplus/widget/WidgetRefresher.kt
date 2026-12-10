package com.health.lifeplus.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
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
 * [WidgetAnimStore.version]; idle ones are restarted by updateAll.
 */
suspend fun refreshLifePlusWidgetsNow(context: Context) {
    WidgetAnimStore.bump()
    widgetRefreshQueued.set(true)
    widgetRefreshMutex.withLock {
        if (!widgetRefreshQueued.compareAndSet(true, false)) return
        val appContext = context.applicationContext
        if (!hasPlacedLifePlusWidgets(appContext)) return
        withContext(Dispatchers.Main) {
            LifePlusWidget().updateAll(appContext)
        }
    }
}
