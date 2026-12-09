package com.health.lifeplus

import android.app.Application
import com.health.lifeplus.widget.WidgetClock
import com.health.lifeplus.widget.WidgetLiveRefresh
import com.health.lifeplus.widget.WidgetTicker
import com.health.lifeplus.work.WorkScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class LifePlusApplication : Application() {
    @Inject lateinit var widgetLiveRefresh: WidgetLiveRefresh

    override fun onCreate() {
        super.onCreate()
        WorkScheduler.schedule(this)
        widgetLiveRefresh.start()
        WidgetClock.schedule(this)
        WidgetTicker.start(this)
    }
}