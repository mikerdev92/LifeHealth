package com.health.lifeplus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.health.lifeplus.widget.refreshLifePlusWidgets
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class LifePlusRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            val entry = EntryPointAccessors.fromApplication(applicationContext, RefreshWorkerEntryPoint::class.java)
            val prefs = entry.preferencesRepository().preferences.first()
            entry.sessionsRepository().applyFallbackClosures()
            if (prefs.stepSyncEnabled) entry.stepSyncRepository().syncTodayIfPossible()
            if (prefs.usageStatsSyncEnabled) entry.usageStatsSyncRepository().syncTodayIfPossible()
            entry.phoneActivitySyncRepository().syncTodayIfPossible()
            refreshLifePlusWidgets(applicationContext)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}