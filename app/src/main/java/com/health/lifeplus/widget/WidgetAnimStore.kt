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

    /**
     * App widget ids whose Glance composition is running AND already listens to [version]
     * and [stepPatches], with how many such sessions each has. Glance replaces a closing
     * session with a new one for the same widget, so two can overlap for a moment: a plain
     * set let the old session's end remove the id the new one had just added, and the
     * widget was then treated as idle (or, the other way round, as live after it ended).
     */
    private val liveSessions = ConcurrentHashMap<Int, Int>()

    /**
     * What one − / + changed: the tapped habit's new row, and today's tip worked out again
     * from the same day copy (sent only if its wording changed).
     */
    data class StepPatch(val line: WidgetItemLine, val tip: String)

    private val _stepPatches = kotlinx.coroutines.flow.MutableSharedFlow<StepPatch>(extraBufferCapacity = 64)
    val stepPatches: kotlinx.coroutines.flow.SharedFlow<StepPatch> = _stepPatches

    /** True when at least one running session received [patch]; false means none listens. */
    fun patch(patch: StepPatch): Boolean {
        if (_stepPatches.subscriptionCount.value == 0) return false
        return _stepPatches.tryEmit(patch)
    }

    fun bump() {
        _version.update { it + 1L }
    }

    fun sessionStarted(appWidgetId: Int) {
        liveSessions.merge(appWidgetId, 1, Int::plus)
    }

    fun sessionEnded(appWidgetId: Int) {
        liveSessions.computeIfPresent(appWidgetId) { _, count -> (count - 1).takeIf { it > 0 } }
    }

    fun isLive(appWidgetId: Int): Boolean = (liveSessions[appWidgetId] ?: 0) > 0
}
