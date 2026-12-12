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
            // Met = 100 % of the limit reached (amount ÷ goal), not merely "stayed under":
            // 1 of 4 cups is 25 %, 4 of 4 is met, 5 of 4 is over the limit (not met).
            val met = !above && (goal <= GOAL_EPSILON || total.total + GOAL_EPSILON >= goal)
            GoalSnapshot(fraction = fraction, met = met, aboveGoal = above)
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

/**
 * How much of one day's goal was achieved, 0..1. Going past the goal never counts extra
 * (capped at 1). For a limit or range, going over lowers the score (goal / total).
 * Null when the day has no record or there is no goal, so it is left out of averages.
 */
fun dayCompletion(total: DayTotal, spec: GoalSpec): Double? {
    val goal = spec.goal
    if (!total.hasData || spec.type == GoalType.NONE || goal == null) return null
    val value = total.total
    fun over(limit: Double) = when {
        value <= limit + GOAL_EPSILON -> 1.0
        value <= GOAL_EPSILON -> 1.0
        else -> limit / value
    }
    val raw = when (spec.type) {
        GoalType.MINIMUM -> if (goal <= GOAL_EPSILON) 1.0 else value / goal
        GoalType.MAXIMUM -> over(goal)
        GoalType.RANGE -> {
            val max = spec.goalMax ?: goal
            if (value + GOAL_EPSILON < goal) (if (goal <= GOAL_EPSILON) 1.0 else value / goal) else over(max)
        }
        GoalType.NONE -> return null
    }
    return raw.coerceIn(0.0, 1.0)
}

/**
 * One day's completion % as amount ÷ goal (the same fraction as Today's progress bar,
 * e.g. 1 of 4 → 0.25), capped at 1. 0 for a day without a record; null without a goal.
 */
fun dayFraction(total: DayTotal, spec: GoalSpec): Double? {
    if (spec.type == GoalType.NONE || spec.goal == null) return null
    if (!total.hasData) return 0.0
    return (goalSnapshot(total, spec).fraction ?: 0.0).coerceIn(0.0, 1.0)
}

/** Average of each logged day's completion, e.g. 66 % and 100 % → 83 %. Null with no logged day. */
fun averageCompletion(points: List<DayPoint>): Double? =
    points.mapNotNull { it.completion }.takeIf { it.isNotEmpty() }?.average()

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
    return Labels.duration(hours, remain)
}
