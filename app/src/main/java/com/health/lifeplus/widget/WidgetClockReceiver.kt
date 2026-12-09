package com.health.lifeplus.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val placed = GlanceAppWidgetManager(appContext)
                    .getGlanceIds(LifePlusWidget::class.java)
                if (placed.isEmpty()) {
                    WidgetClock.cancel(appContext)
                    WidgetTicker.stop()
                } else {
                    WidgetAnimStore.bump()
                    refreshLifePlusWidgetsNow(appContext)
                    WidgetClock.schedule(appContext)
                    WidgetTicker.start(appContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
