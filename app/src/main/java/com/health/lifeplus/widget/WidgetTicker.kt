package com.health.lifeplus.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps home widgets alive with a 1s in-process refresh while the app process runs.
 * AlarmManager alone is throttled on modern Android and cannot reliably tick every second.
 */
object WidgetTicker {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun start(context: Context) {
        val appContext = context.applicationContext
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                val placed = runCatching {
                    GlanceAppWidgetManager(appContext)
                        .getGlanceIds(LifePlusWidget::class.java)
                        .isNotEmpty()
                }.getOrDefault(false)
                if (placed) {
                    WidgetAnimStore.bump()
                    // Force a full Glance rebuild so background bitmaps repaint with the clock.
                    runCatching { refreshLifePlusWidgetsNow(appContext) }
                    WidgetClock.schedule(appContext)
                } else {
                    WidgetClock.cancel(appContext)
                }
                delay(1_000L)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
