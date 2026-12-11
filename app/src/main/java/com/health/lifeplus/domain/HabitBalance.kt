package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType

/** Windows for the habit-balance polygon on Stats. */
enum class BalanceRange(val days: Int) {
    WEEK(7),
    HALF_MONTH(15),
    MONTH(30),
}

/**
 * One corner of the polygon: the average of every day's completion % (amount ÷ goal)
 * in the window. A day without a record counts 0 %, so 1/4 and 1/4 over 7 days → 7 %.
 */
data class BalanceEntry(
    val item: DashItem,
    /** Sum of each day's completion (capped at 100 %) ÷ days in the window; null with no record at all. */
    val score: Float?,
    val metDays: Int,
    val loggedDays: Int,
    val days: Int,
) {
    /** 0..1 for drawing; a habit with no record sits at the centre. */
    val rate: Float get() = score ?: 0f
    val percent: Int? get() = score?.let { Math.round(it * 100) }
}

data class HabitBalance(
    val range: BalanceRange,
    val entries: List<BalanceEntry>,
) {
    /** Habits averaging at least [STRONG_RATE], best first. */
    val strong: List<BalanceEntry> get() = entries.filter { (it.score ?: -1f) >= STRONG_RATE }.sortedByDescending { it.score }

    /** Logged habits averaging under [WEAK_RATE], weakest first (no record is not "weak"). */
    val weak: List<BalanceEntry> get() = entries.filter { it.score != null && it.score < WEAK_RATE }.sortedBy { it.score }

    /** Habits with no record in the window. */
    val unlogged: List<BalanceEntry> get() = entries.filter { it.score == null }

    companion object {
        const val STRONG_RATE = 0.8f
        const val WEAK_RATE = 0.5f
    }
}

/** Habits with a goal, in their usual order, with goal-met days over the bundle's window. */
fun buildHabitBalance(bundle: PeriodBundle, range: BalanceRange): HabitBalance =
    HabitBalance(
        range = range,
        entries = bundle.items
            .filter { it.item.goal != null && it.item.goalType != GoalType.NONE }
            .map { stats ->
                BalanceEntry(
                    item = stats.item,
                    score = windowCompletion(stats.item, stats.points, range.days)?.toFloat(),
                    metDays = stats.points.count { it.met == true },
                    loggedDays = stats.points.count { it.hasData },
                    days = range.days,
                )
            },
    )

/**
 * Average of each day's completion % over the whole window. A day's % is amount ÷ goal,
 * the same fraction as Today's progress bar (1 of 4 → 25 %), capped at 100 %.
 * Unlogged days add 0 %. E.g. 1/4 yesterday and 1/4 today over 7 days → (25 + 25) / 7 = 7 %.
 * Null when the habit has no record in the window, so "no records" stays apart from a low score.
 */
fun windowCompletion(item: DashItem, points: List<DayPoint>, days: Int): Double? {
    if (points.none { it.hasData } || days <= 0) return null
    val spec = GoalSpec(item.goalType, item.goal, item.goalMax)
    return points.sumOf { dayFraction(DayTotal(it.hasData, it.total), spec) ?: 0.0 } / days
}
