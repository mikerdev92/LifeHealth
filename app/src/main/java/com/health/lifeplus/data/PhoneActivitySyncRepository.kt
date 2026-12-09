package com.health.lifeplus.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CallLog
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.data.preferences.PreferencesRepository
import kotlinx.coroutines.flow.first
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneActivitySyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: LifePlusDatabase,
    private val profilesRepository: ProfilesRepository,
    private val usageStatsSyncRepository: UsageStatsSyncRepository,
    private val clock: DeviceClock,
    private val preferences: PreferencesRepository,
) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun hasCallPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    fun hasSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasUsageAccess(): Boolean = usageStatsSyncRepository.hasUsageAccess()

    fun usageAccessSettingsIntent(): Intent = usageStatsSyncRepository.usageAccessSettingsIntent()

    suspend fun syncRange(from: LocalDate, to: LocalDate): Boolean {
        profilesRepository.ensureCatalogItems()
        val profileId = profilesRepository.ensureActiveProfile()
        var any = false
        var day = from
        while (!day.isAfter(to)) {
            if (syncCallsForDay(profileId, day)) any = true
            if (syncMessagesForDay(profileId, day)) any = true
            if (usageStatsSyncRepository.syncDayIfPossible(profileId, day)) any = true
            day = day.plusDays(1)
        }
        return any
    }

    suspend fun syncTodayIfPossible(): Boolean = syncRange(clock.today(), clock.today())

    private suspend fun syncCallsForDay(profileId: Long, day: LocalDate): Boolean {
        if (!hasCallPermission() || !preferences.preferences.first().callAccessEnabled) return false
        val callsItem = database.items().byBuiltInKey(profileId, "calls") ?: return false
        val minutesItem = database.items().byBuiltInKey(profileId, "call_minutes") ?: return false
        val (startMs, endMs) = dayBoundsMs(day)
        var count = 0
        var durationSec = 0L
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.DATE, CallLog.Calls.DURATION),
            "${CallLog.Calls.DATE} >= ? AND ${CallLog.Calls.DATE} < ?",
            arrayOf(startMs.toString(), endMs.toString()),
            null,
        )?.use { cursor ->
            val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
            val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
            while (cursor.moveToNext()) {
                if (dateIdx < 0) continue
                count += 1
                if (durIdx >= 0) durationSec += cursor.getLong(durIdx).coerceAtLeast(0L)
            }
        } ?: return false
        replaceDeviceRecord(profileId, callsItem.id, day, count.toDouble(), callsItem.unitLabel)
        replaceDeviceRecord(
            profileId,
            minutesItem.id,
            day,
            durationSec / 60.0,
            minutesItem.unitLabel,
        )
        return true
    }

    private suspend fun syncMessagesForDay(profileId: Long, day: LocalDate): Boolean {
        if (!hasSmsPermission() || !preferences.preferences.first().messageAccessEnabled) return false
        val item = database.items().byBuiltInKey(profileId, "messages") ?: return false
        val (startMs, endMs) = dayBoundsMs(day)
        var count = 0
        context.contentResolver.query(
            Telephony.Sms.Sent.CONTENT_URI,
            arrayOf(Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} < ?",
            arrayOf(startMs.toString(), endMs.toString()),
            null,
        )?.use { cursor ->
            count = countRows(cursor)
        } ?: return false
        replaceDeviceRecord(profileId, item.id, day, count.toDouble(), item.unitLabel)
        return true
    }

    private fun countRows(cursor: Cursor): Int {
        var n = 0
        while (cursor.moveToNext()) n += 1
        return n
    }

    private suspend fun replaceDeviceRecord(
        profileId: Long,
        itemId: Long,
        day: LocalDate,
        value: Double,
        unit: String,
    ) {
        val dayKey = day.toString()
        // Auto metrics own the day total — drop any leftover manual Start/+/- entries.
        database.records().forItemDay(profileId, dayKey, itemId)
            .forEach { database.records().delete(it.id) }
        database.records().insert(
            RecordEntity(
                profileId = profileId,
                itemId = itemId,
                localDate = dayKey,
                localTime = clock.time().format(timeFormat),
                timeZone = clock.zone().id,
                value = value,
                secondValue = null,
                unitSnapshot = unit,
                source = SOURCE_DEVICE,
                estimated = true,
                note = null,
                sessionId = null,
            ),
        )
    }

    private fun dayBoundsMs(day: LocalDate): Pair<Long, Long> {
        val zone = clock.zone()
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    private companion object {
        const val SOURCE_DEVICE = "device"
    }
}
