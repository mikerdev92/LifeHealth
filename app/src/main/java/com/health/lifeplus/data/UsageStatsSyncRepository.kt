package com.health.lifeplus.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.RecordEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageStatsSyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: LifePlusDatabase,
    private val profilesRepository: ProfilesRepository,
    private val clock: DeviceClock,
) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    suspend fun syncTodayIfPossible(): Boolean {
        if (!hasUsageAccess()) return false
        val usage = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val start = clock.today().atStartOfDay(clock.zone()).toInstant().toEpochMilli()
        val end = clock.instant().toEpochMilli()
        val events = usage.queryEvents(start, end)
        var foregroundMs = 0L
        var lastResume: Long? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != context.packageName) continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> lastResume = event.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    val resume = lastResume
                    if (resume != null && event.timeStamp > resume) {
                        foregroundMs += event.timeStamp - resume
                    }
                    lastResume = null
                }
            }
        }
        if (foregroundMs <= 0L) return false
        val minutes = foregroundMs / 60_000.0
        val profileId = profilesRepository.ensureActiveProfile()
        val item = database.items().byBuiltInKey(profileId, "screen") ?: return false
        val day = clock.today().toString()
        database.records().forItemDay(profileId, day, item.id)
            .filter { it.source == SOURCE_USAGE }
            .forEach { database.records().delete(it.id) }
        database.records().insert(
            RecordEntity(
                profileId = profileId,
                itemId = item.id,
                localDate = day,
                localTime = clock.time().format(timeFormat),
                timeZone = clock.zone().id,
                value = minutes,
                secondValue = null,
                unitSnapshot = item.unitLabel,
                source = SOURCE_USAGE,
                estimated = true,
                note = null,
                sessionId = null,
            ),
        )
        return true
    }

    private companion object {
        const val SOURCE_USAGE = "usage"
    }
}