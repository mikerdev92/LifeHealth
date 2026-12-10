package com.health.lifeplus.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Midnight rollover and system time/zone changes: reload "today" values on the widget. */
class WidgetClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!hasPlacedLifePlusWidgets(appContext)) {
                    WidgetClock.cancel(appContext)
                } else {
                    refreshLifePlusWidgetsNow(appContext)
                    WidgetClock.schedule(appContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
