package com.health.lifeplus.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class WidgetStepAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val itemId = parameters[ITEM_ID]?.toLongOrNull() ?: return
        val direction = parameters[DIRECTION]?.toIntOrNull() ?: return
        if (itemId <= 0L || direction == 0) return
        val appContext = context.applicationContext
        Log.i(TAG, "step itemId=$itemId direction=$direction")
        val entry = EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
        val repo = entry.widgetRepository()
        runCatching {
            val profileId = repo.activeProfileId()
            repo.applyStep(profileId, itemId, direction)
        }.onFailure {
            Log.e(TAG, "applyStep failed", it)
        }
        delay(30)
        WidgetAnimStore.bump()
        withContext(Dispatchers.Main) {
            runCatching { LifePlusWidget().update(appContext, glanceId) }
            runCatching { refreshLifePlusWidgetsNow(appContext) }
            // Also poke the system AppWidgetManager for stubborn launchers/emulators.
            runCatching {
                val manager = android.appwidget.AppWidgetManager.getInstance(appContext)
                val id = GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
                manager.notifyAppWidgetViewDataChanged(id, android.R.id.background)
            }
        }
        WidgetTicker.start(appContext)
        WidgetClock.schedule(appContext)
    }

    companion object {
        private const val TAG = "LifeHealthWidget"
        // Strings are the most reliable ActionParameters type across Glance versions.
        val ITEM_ID = ActionParameters.Key<String>("item_id")
        val DIRECTION = ActionParameters.Key<String>("direction")
    }
}
