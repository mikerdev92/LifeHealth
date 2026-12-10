package com.health.lifeplus.widget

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

    fun bump() {
        _version.update { it + 1L }
    }
}
