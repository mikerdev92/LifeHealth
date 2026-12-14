package com.health.lifeplus.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Runs widget − / + steps one after another, in tap order. */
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

    /** Queues one step and suspends until it is saved (and drawn), keeping tap order. */
    suspend fun run(appContext: Context, appWidgetId: Int, itemId: Long, direction: Int) {
        val done = CompletableDeferred<Unit>()
        steps.trySend {
            try {
                val repo = EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
                    .widgetRepository()
                repo.applyWidgetStep(appWidgetId, itemId, direction)
            } finally {
                done.complete(Unit)
            }
        }
        done.await()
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
        val appContext = context.applicationContext
        val appWidgetId = runCatching { GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId) }
            .getOrDefault(WIDGET_DESIGNER_TEMPLATE_ID)
        // Wait for the save here. This callback runs inside the tap's broadcast, and the
        // broadcast is what keeps the process alive: the old fire-and-forget queue returned at
        // once, so after the app was closed (process cached, frozen or killed by the system
        // right after the broadcast) a tap could be dropped before it was saved. The step is
        // a single write on the in-memory day copy, so the next tap is barely held back.
        withContext(NonCancellable) {
            WidgetStepQueue.run(appContext, appWidgetId, itemId, direction)
        }
    }

    companion object {
        // Strings are the most reliable ActionParameters type across Glance versions.
        val ITEM_ID = ActionParameters.Key<String>("item_id")
        val DIRECTION = ActionParameters.Key<String>("direction")
    }
}
