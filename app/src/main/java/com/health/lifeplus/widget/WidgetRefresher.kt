package com.health.lifeplus.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun refreshLifePlusWidgets(context: Context) {
    refreshLifePlusWidgetsNow(context)
}

suspend fun refreshLifePlusWidgetsNow(context: Context) {
    val appContext = context.applicationContext
    withContext(Dispatchers.Main) {
        LifePlusWidget().updateAll(appContext)
    }
}
