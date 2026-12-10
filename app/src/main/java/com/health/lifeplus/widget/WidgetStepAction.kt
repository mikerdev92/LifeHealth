package com.health.lifeplus.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Runs widget − / + steps off the tap path, one after another, in tap order. */
internal object WidgetStepQueue {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val steps = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (step in steps) {
                runCatching { step() }.onFailure { Log.e("LifeHealthWidget", "applyStep failed", it) }
            }
        }
    }

    fun submit(appContext: Context, glanceId: GlanceId, itemId: Long, direction: Int) {
        // Any update event puts the live Glance session in its interactive mode (20 redraws
        // a second for 5 s instead of 5), so the ease runs smoothly. Not waited for.
        scope.launch { runCatching { LifePlusWidget().update(appContext, glanceId) } }
        steps.trySend {
            val repo = EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
                .widgetRepository()
            repo.applyStep(repo.activeProfileId(), itemId, direction)
        }
    }
}

class WidgetStepAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val itemId = parameters[ITEM_ID]?.toLongOrNull() ?: return
        val direction = parameters[DIRECTION]?.toIntOrNull() ?: return
        if (itemId <= 0L || direction == 0) return
        // Return at once: Android delivers widget taps one at a time, so any work done here
        // holds back the next tap. The step is queued and saved in the background, in order.
        WidgetStepQueue.submit(context.applicationContext, glanceId, itemId, direction)
    }

    companion object {
        // Strings are the most reliable ActionParameters type across Glance versions.
        val ITEM_ID = ActionParameters.Key<String>("item_id")
        val DIRECTION = ActionParameters.Key<String>("direction")
    }
}
