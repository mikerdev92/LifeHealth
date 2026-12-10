package com.health.lifeplus.reminder

import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.domain.dayTotal
import com.health.lifeplus.domain.goalSnapshot
import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.GoalSpec
import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ReminderDelivery {
    fun inQuietHours(prefs: UserPreferences, now: LocalTime = LocalTime.now()): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val minute = now.hour * 60 + now.minute
        val start = prefs.quietHoursStartMinute
        val end = prefs.quietHoursEndMinute
        return if (start <= end) {
            minute in start until end
        } else {
            minute >= start || minute < end
        }
    }

    /** When the current quiet period ends (local time), for holding a reminder until then. */
    fun quietHoursEndMillis(prefs: UserPreferences, now: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Long {
        val end = LocalTime.of(prefs.quietHoursEndMinute / 60, prefs.quietHoursEndMinute % 60)
        var at = now.with(end).withSecond(0).withNano(0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.toInstant().toEpochMilli()
    }

    fun goalMetSkip(
        prefs: UserPreferences,
        item: TrackingItemEntity?,
        recordsToday: List<Double>,
    ): Boolean {
        if (!prefs.skipReminderWhenGoalMet || item == null) return false
        val goal = item.goal ?: return false
        val total = dayTotal(recordsToday, Aggregation.valueOf(item.aggregation))
        val snap = goalSnapshot(
            total,
            GoalSpec(type = GoalType.valueOf(item.goalType), goal = goal, goalMax = item.goalMax),
        )
        return snap.met == true
    }

    fun weekdayAllowed(reminder: ReminderEntity, date: LocalDate = LocalDate.now()): Boolean =
        dayIncluded(reminder.weekdayMask, date.dayOfWeek)

    /** Mon = bit 0 … Sun = bit 6. A reminder saved with no days at all rings every day. */
    fun dayIncluded(mask: Int, day: java.time.DayOfWeek): Boolean {
        val days = mask and ALL_DAYS
        if (days == 0) return true
        return days and (1 shl (day.value - 1)) != 0
    }

    const val ALL_DAYS = 0x7F

    /** Next time a daily reminder at [hour]:[minute] on the days in [mask] rings, or null. */
    fun nextTrigger(
        hour: Int,
        minute: Int,
        mask: Int,
        now: java.time.ZonedDateTime = java.time.ZonedDateTime.now(zone()),
    ): java.time.ZonedDateTime? {
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var date = now.toLocalDate()
        repeat(8) {
            if (dayIncluded(mask, date.dayOfWeek)) {
                val candidate = java.time.ZonedDateTime.of(date, time, now.zone)
                if (candidate.isAfter(now)) return candidate
            }
            date = date.plusDays(1)
        }
        return null
    }

    fun zone(): ZoneId = ZoneId.systemDefault()
}