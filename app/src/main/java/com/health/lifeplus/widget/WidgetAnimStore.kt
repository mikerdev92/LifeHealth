package com.health.lifeplus.widget

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Data-change signal for home widgets. The running Glance composition observes [version]
 * and reloads its state from Room when it changes. It is bumped only when data or
 * settings change, never on a timer: motion comes from launcher-driven effects (WidgetFx).
 */
object WidgetAnimStore {
    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version

    /** App widget ids whose Glance composition is running and already follows [version]. */
    private val liveSessions = ConcurrentHashMap.newKeySet<Int>()

    /**
     * What one − / + changed: the tapped habit's new row, and today's tip worked out again
     * from the same day copy (sent only if its wording changed).
     */
    data class StepPatch(val line: WidgetItemLine, val tip: String)

    private val _stepPatches = kotlinx.coroutines.flow.MutableSharedFlow<StepPatch>(extraBufferCapacity = 32)
    val stepPatches: kotlinx.coroutines.flow.SharedFlow<StepPatch> = _stepPatches

    fun patch(patch: StepPatch) {
        _stepPatches.tryEmit(patch)
    }

    fun bump() {
        _version.update { it + 1L }
    }

    fun sessionStarted(appWidgetId: Int) {
        liveSessions.add(appWidgetId)
    }

    fun sessionEnded(appWidgetId: Int) {
        liveSessions.remove(appWidgetId)
    }

    fun isLive(appWidgetId: Int): Boolean = appWidgetId in liveSessions
}
