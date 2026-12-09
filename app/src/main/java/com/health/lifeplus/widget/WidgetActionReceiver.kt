package com.health.lifeplus.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class WidgetActionReceiver : BroadcastReceiver() {
    @Inject lateinit var widgetRepository: WidgetRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_STEP) return
        val pending = goAsync()
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
        val direction = intent.getIntExtra(EXTRA_DIRECTION, 0)
        val appContext = context.applicationContext
        if (itemId <= 0L || direction == 0) {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val profileId = widgetRepository.activeProfileId()
                widgetRepository.applyStep(profileId, itemId, direction)
            }
            runCatching { refreshLifePlusWidgetsNow(appContext) }
            WidgetTicker.start(appContext)
            WidgetClock.schedule(appContext)
            pending.finish()
        }
    }

    companion object {
        const val ACTION_STEP = "com.health.lifeplus.widget.STEP"
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_DIRECTION = "direction"
    }
}
