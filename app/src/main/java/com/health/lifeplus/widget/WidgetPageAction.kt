package com.health.lifeplus.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WidgetPageAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val direction = parameters[DIRECTION] ?: return
        if (direction == 0) return
        val appContext = context.applicationContext
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
        }.getOrNull() ?: return
        val entry = EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
        val repo = entry.widgetRepository()
        val pageCount = withContext(Dispatchers.IO) {
            repo.renderState(appWidgetId).pageCount
        }
        WidgetPageStore.move(appContext, appWidgetId, direction, pageCount)
        withContext(Dispatchers.Main) {
            runCatching { refreshLifePlusWidgetsNow(appContext) }
        }
    }

    companion object {
        val DIRECTION = ActionParameters.Key<Int>("page_direction")
    }
}
