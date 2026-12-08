package com.health.lifeplus.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll

suspend fun refreshLifePlusWidgets(context: Context) {
    LifePlusWidget().updateAll(context)
}