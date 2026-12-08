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
        val pending = goAsync()
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
        val direction = intent.getIntExtra(EXTRA_DIRECTION, 0)
        if (itemId <= 0 || direction == 0) {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val profileId = widgetRepository.activeProfileId()
                if (!widgetRepository.applyStep(profileId, itemId, direction)) return@runCatching
            }
            pending.finish()
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_DIRECTION = "direction"
    }
}