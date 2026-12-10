package com.health.lifeplus.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.health.lifeplus.data.local.ReminderEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** Whether reminders can ring on the exact minute (Android 12+ needs the user's OK). */
    fun exactAllowed(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(reminder: ReminderEntity) {
        cancel(reminder.id)
        if (!reminder.enabled) return
        val next = nextTrigger(reminder) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(next.toInstant().toEpochMilli(), pending)
    }

    /** Exact (on the minute) when Android allows it, otherwise the closest the system permits. */
    private fun setAlarm(triggerAt: Long, pending: PendingIntent) {
        if (exactAllowed()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun cancel(reminderId: Long) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pending)
    }

    fun rescheduleAll(reminders: List<ReminderEntity>) {
        reminders.filter { it.enabled }.forEach(::schedule)
    }

    fun scheduleSnooze(reminder: ReminderEntity, minutes: Int) {
        scheduleOneShot(reminder, System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L)
    }

    /** One extra delivery at [triggerAt] (snooze or held over quiet hours); the daily alarm is separate. */
    fun scheduleOneShot(reminder: ReminderEntity, triggerAt: Long) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminder.id)
            putExtra(ReminderReceiver.EXTRA_SNOOZE, true)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            snoozeRequestCode(reminder.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(triggerAt, pending)
    }

    private fun snoozeRequestCode(reminderId: Long): Int = (reminderId + 100_000).toInt()

    private fun nextTrigger(reminder: ReminderEntity): ZonedDateTime? {
        val zone = ZoneId.systemDefault()
        val time = LocalTime.of(reminder.hour, reminder.minute)
        var date = LocalDate.now(zone)
        repeat(14) {
            val dow = date.dayOfWeek
            if (weekdayIncluded(reminder.weekdayMask, dow)) {
                val candidate = ZonedDateTime.of(date, time, zone)
                if (candidate.isAfter(ZonedDateTime.now(zone))) return candidate
            }
            date = date.plusDays(1)
        }
        return null
    }

    private fun weekdayIncluded(mask: Int, day: DayOfWeek): Boolean =
        ReminderDelivery.dayIncluded(mask, day)
}