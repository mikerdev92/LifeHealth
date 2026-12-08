package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

const val GOAL_EPSILON = 1e-6

data class DayTotal(
    val hasData: Boolean,
    val total: Double,
)

data class GoalSpec(
    val type: GoalType,
    val goal: Double?,
    val goalMax: Double? = null,
)

data class GoalSnapshot(
    val fraction: Double?,
    val met: Boolean?,
    val aboveGoal: Boolean,
)

fun dayTotal(values: List<Double>, aggregation: Aggregation): DayTotal {
    if (values.isEmpty()) return DayTotal(hasData = false, total = 0.0)
    val total = when (aggregation) {
        Aggregation.SUM -> values.sum()
        Aggregation.LATEST -> values.last()
    }
    return DayTotal(hasData = true, total = total)
}

fun goalSnapshot(total: DayTotal, spec: GoalSpec): GoalSnapshot {
    val goal = spec.goal
    if (!total.hasData || spec.type == GoalType.NONE || goal == null) {
        return GoalSnapshot(fraction = null, met = null, aboveGoal = false)
    }
    return when (spec.type) {
        GoalType.MINIMUM -> {
            val fraction = if (goal <= GOAL_EPSILON) 1.0 else total.total / goal
            GoalSnapshot(
                fraction = fraction,
                met = total.total + GOAL_EPSILON >= goal,
                aboveGoal = false,
            )
        }
        GoalType.MAXIMUM -> {
            val above = total.total > goal + GOAL_EPSILON
            val fraction = if (goal <= GOAL_EPSILON) {
                if (total.total <= GOAL_EPSILON) 0.0 else 1.0
            } else {
                total.total / goal
            }
            GoalSnapshot(fraction = fraction, met = !above, aboveGoal = above)
        }
        GoalType.RANGE -> {
            val max = spec.goalMax ?: goal
            val met = total.total + GOAL_EPSILON >= goal && total.total <= max + GOAL_EPSILON
            val fraction = if (max <= GOAL_EPSILON) 1.0 else total.total / max
            GoalSnapshot(
                fraction = fraction,
                met = met,
                aboveGoal = total.total > max + GOAL_EPSILON,
            )
        }
        GoalType.NONE -> GoalSnapshot(fraction = null, met = null, aboveGoal = false)
    }
}

fun canApplyDelta(total: DayTotal, delta: Double, min: Double, max: Double?): Boolean {
    if (!delta.isFinite()) return false
    val current = if (total.hasData) total.total else 0.0
    val next = current + delta
    if (!next.isFinite()) return false
    if (next < min - GOAL_EPSILON) return false
    if (max != null && next > max + GOAL_EPSILON) return false
    return true
}

fun withinBounds(total: DayTotal, min: Double, max: Double?): Boolean {
    if (!total.hasData) return true
    return canApplyDelta(DayTotal(hasData = false, total = 0.0), total.total, min, max)
}

fun roundTo(value: Double, decimals: Int): Double {
    if (!value.isFinite()) return value
    if (decimals <= 0) return round(value)
    val factor = 10.0.pow(decimals)
    return round(value * factor) / factor
}

fun formatPlain(value: Double, decimals: Int, locale: Locale): String {
    val rounded = roundTo(value, decimals)
    val format = java.text.NumberFormat.getNumberInstance(locale)
    format.isGroupingUsed = false
    if (decimals <= 0 || kotlin.math.abs(rounded - rounded.toLong()) < GOAL_EPSILON) {
        format.maximumFractionDigits = 0
    } else {
        format.minimumFractionDigits = 0
        format.maximumFractionDigits = decimals
    }
    return format.format(rounded)
}

fun formatGrouped(value: Double, locale: Locale): String {
    return java.text.NumberFormat.getIntegerInstance(locale).format(round(value).toLong())
}

fun formatMinutes(minutes: Double): String {
    val total = round(minutes).toInt().coerceAtLeast(0)
    val hours = total / 60
    val remain = total % 60
    return when {
        hours > 0 && remain > 0 -> "$hours h $remain m"
        hours > 0 -> "$hours h"
        else -> "$remain m"
    }
}
