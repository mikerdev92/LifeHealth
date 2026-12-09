package com.health.lifeplus.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object WorkScheduler {
    private const val UNIQUE_NAME = "lifeplus_refresh"
    private const val WIDGET_RELOCK = "lifeplus_widget_relock"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<LifePlusRefreshWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun scheduleWidgetRelock(context: Context, delayMillis: Long) {
        val request = OneTimeWorkRequestBuilder<WidgetRelockWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WIDGET_RELOCK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelWidgetRelock(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WIDGET_RELOCK)
    }
}