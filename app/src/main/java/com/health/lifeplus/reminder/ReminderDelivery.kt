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

    fun weekdayAllowed(reminder: ReminderEntity, date: LocalDate = LocalDate.now()): Boolean {
        val bit = 1 shl (date.dayOfWeek.value - 1)
        return reminder.weekdayMask and bit != 0
    }

    fun zone(): ZoneId = ZoneId.systemDefault()
}