package com.health.lifeplus.widget

import android.content.Context
import androidx.room.InvalidationTracker
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.text.AppText
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Repaints home-screen widgets after the same records the dashboard writes. */
@Singleton
class WidgetLiveRefresh @Inject constructor(
    @ApplicationContext private val context: Context,
    database: LifePlusDatabase,
    private val profilesRepository: ProfilesRepository,
    private val widgetRepository: dagger.Lazy<WidgetRepository>,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var started = false

    init {
        database.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(
                "records",
                "tracking_items",
                "sessions",
                "widget_instances",
            ) {
                override fun onInvalidated(tables: Set<String>) {
                    schedule(recordsOnly = tables.all { it == "records" })
                }
            },
        )
    }

    fun start() {
        if (started) return
        started = true
        schedule()
        // Widgets follow the active profile: repaint with that profile's data and design.
        scope.launch {
            profilesRepository.activeProfileId.distinctUntilChanged().drop(1).collect { schedule() }
        }
        scope.launch {
            AppText.state.distinctUntilChangedBy { it.lang }.drop(1).collect { schedule() }
        }
        WidgetClock.schedule(context)
    }

    private fun schedule(recordsOnly: Boolean = false) {
        synchronized(this) {
            job?.cancel()
            job = scope.launch {
                delay(120)
                // The widget's own − / + is already drawn from its day copy: no reload.
                if (recordsOnly && runCatching { widgetRepository.get().dayCopyIsCurrent() }.getOrDefault(false)) {
                    return@launch
                }
                runCatching { refreshLifePlusWidgetsNow(context) }
                WidgetClock.schedule(context)
            }
        }
    }
}
