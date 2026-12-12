package com.health.lifeplus.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.RecordEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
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
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    suspend fun syncTodayIfPossible(): Boolean {
        val profileId = profilesRepository.ensureActiveProfile()
        return syncDayIfPossible(profileId, clock.today())
    }

    suspend fun syncDayIfPossible(profileId: Long, day: LocalDate): Boolean {
        if (!hasUsageAccess()) return false
        val item = database.items().byBuiltInKey(profileId, "screen") ?: return false
        val minutes = screenOnMinutes(day) ?: return false
        val dayKey = day.toString()
        // Replace the whole day value so old manual Start/+/- logs cannot stack with auto sync.
        database.records().forItemDay(profileId, dayKey, item.id)
            .forEach { database.records().delete(it.id) }
        database.records().insert(
            RecordEntity(
                profileId = profileId,
                itemId = item.id,
                localDate = dayKey,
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

    private fun screenOnMinutes(day: LocalDate): Double? {
        val usage = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val zone = clock.zone()
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val endExclusive = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = minOf(endExclusive, clock.instant().toEpochMilli())
        if (end <= start) return null
        val maxMinutes = (end - start) / 60_000.0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val interactive = interactiveScreenMinutes(usage, start, end)
            if (interactive != null) return interactive.coerceIn(0.0, maxMinutes)
        }

        // Fallback: summed app foreground can over-count on some OEMs — never exceed wall clock.
        val stats = usage.queryAndAggregateUsageStats(start, end)
        val total = stats.values.sumOf { it.totalTimeInForeground }
        if (total <= 0L) return 0.0
        return (total / 60_000.0).coerceIn(0.0, maxMinutes)
    }

    private fun interactiveScreenMinutes(
        usage: UsageStatsManager,
        start: Long,
        end: Long,
    ): Double? {
        val events = usage.queryEvents(start, end)
        var onMs = 0L
        var lastOn: Long? = null
        var sawEvent = false
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    sawEvent = true
                    lastOn = event.timeStamp.coerceAtLeast(start)
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    sawEvent = true
                    val resume = lastOn
                    if (resume != null && event.timeStamp > resume) {
                        onMs += event.timeStamp - resume
                    }
                    lastOn = null
                }
            }
        }
        lastOn?.let { resume ->
            if (end > resume) onMs += end - resume
        }
        if (!sawEvent) return null
        return onMs / 60_000.0
    }

    private companion object {
        const val SOURCE_USAGE = "usage"
    }
}
