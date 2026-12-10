package com.health.lifeplus.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors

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
        val entry = EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
        val repo = entry.widgetRepository()
        runCatching {
            val profileId = repo.activeProfileId()
            // applyStep saves the record, starts the ring/bar transition and the repaint burst.
            repo.applyStep(profileId, itemId, direction)
        }.onFailure {
            Log.e(TAG, "applyStep failed", it)
        }
    }

    companion object {
        private const val TAG = "LifeHealthWidget"
        // Strings are the most reliable ActionParameters type across Glance versions.
        val ITEM_ID = ActionParameters.Key<String>("item_id")
        val DIRECTION = ActionParameters.Key<String>("direction")
    }
}
