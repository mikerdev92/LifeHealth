package com.health.lifeplus.work

import com.health.lifeplus.data.PhoneActivitySyncRepository
import com.health.lifeplus.data.SessionsRepository
import com.health.lifeplus.data.StepSyncRepository
import com.health.lifeplus.data.UsageStatsSyncRepository
import com.health.lifeplus.data.preferences.PreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RefreshWorkerEntryPoint {
    fun sessionsRepository(): SessionsRepository
    fun preferencesRepository(): PreferencesRepository
    fun stepSyncRepository(): StepSyncRepository
    fun usageStatsSyncRepository(): UsageStatsSyncRepository
    fun phoneActivitySyncRepository(): PhoneActivitySyncRepository
}