package com.health.lifeplus

import android.app.Application
import com.health.lifeplus.work.WorkScheduler
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class LifePlusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WorkScheduler.schedule(this)
    }
}