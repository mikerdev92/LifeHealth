package com.health.lifeplus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.health.lifeplus.widget.refreshLifePlusWidgets

class WidgetRelockWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        refreshLifePlusWidgets(applicationContext)
        return Result.success()
    }
}
