package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate

data class StatsAdvice(
    val message: String,
    val positive: Boolean,
)

/**
 * Short health tip from **today's** logged value (not the period average).
 */
fun buildStatsAdvice(stats: ItemPeriodStats, today: LocalDate = LocalDate.now()): StatsAdvice {
    val title = stats.item.title
    val key = stats.item.builtInKey.orEmpty()
    val todayPoint = stats.points.firstOrNull { it.date == today }
    val todayValue = todayPoint?.takeIf { it.hasData }?.total
    val goal = stats.item.goal
    if (todayValue == null) {
        return StatsAdvice(
            message = "No $title logged today yet — add today's result to get a health tip.",
            positive = true,
        )
    }
    if (goal == null || stats.item.goalType == GoalType.NONE) {
        return StatsAdvice(
            message = "Today's $title is recorded. Keep tracking to spot healthy patterns.",
            positive = true,
        )
    }
    return when (stats.item.goalType) {
        GoalType.MINIMUM -> if (todayValue + GOAL_EPSILON >= goal) {
            StatsAdvice(goodKeepMessage(key, title, todayValue), true)
        } else {
            StatsAdvice(doMoreMessage(key, title, todayValue, goal), false)
        }
        GoalType.MAXIMUM -> if (todayValue <= goal + GOAL_EPSILON) {
            StatsAdvice(goodLimitMessage(key, title, todayValue), true)
        } else {
            StatsAdvice(cutBackMessage(key, title, todayValue, goal), false)
        }
        GoalType.RANGE -> {
            val max = stats.item.goalMax ?: goal
            when {
                todayValue + GOAL_EPSILON < goal ->
                    StatsAdvice(doMoreMessage(key, title, todayValue, goal), false)
                todayValue > max + GOAL_EPSILON ->
                    StatsAdvice(cutBackMessage(key, title, todayValue, max), false)
                else -> StatsAdvice(goodKeepMessage(key, title, todayValue), true)
            }
        }
        GoalType.NONE -> StatsAdvice(
            message = "Today's $title is recorded. Keep tracking to spot healthy patterns.",
            positive = true,
        )
    }
}

private fun fmt(value: Double): String =
    if (kotlin.math.abs(value - value.toLong()) < 0.05) value.toLong().toString()
    else String.format("%.1f", value)

private fun doMoreMessage(key: String, title: String, today: Double, goal: Double): String = when (key) {
    "water" -> "Today you logged ${fmt(today)} cups — drink more water toward ${fmt(goal)}. Low intake isn't good for hydration."
    "steps" -> "Today ${fmt(today)} steps — move more toward ${fmt(goal)}. Low activity isn't good for heart health."
    "sleep" -> "Today's sleep is short of your goal — rest more. Too little sleep isn't good for recovery."
    "reading" -> "Today's reading is under your goal — read a bit more; it's good for focus."
    else -> "Today's $title (${fmt(today)}) is under ${fmt(goal)} — do more; lifting it is better for your health."
}

private fun cutBackMessage(key: String, title: String, today: Double, goal: Double): String = when (key) {
    "coffee" -> "Today ${fmt(today)} cups of coffee — cut back under ${fmt(goal)}. Over the limit isn't good for sleep."
    "cigarettes" -> "Today ${fmt(today)} cigarettes — reduce toward zero. Any smoking is harmful."
    "calls" -> "Today ${fmt(today)} calls — ease off if you can. Heavy calling can drain focus and rest."
    "call_minutes" -> "Today ${fmt(today)} call minutes — shorten calls when possible for calmer focus time."
    "messages" -> "Today ${fmt(today)} messages sent — slow the pace if it feels draining."
    "screen" -> "Today ${fmt(today)} min screen-on — cut back under ${fmt(goal)}. Long screen time isn't good for eyes and sleep."
    else -> "Today's $title (${fmt(today)}) is over ${fmt(goal)} — do less; over the limit isn't good for your health."
}

private fun goodKeepMessage(key: String, title: String, today: Double): String = when (key) {
    "water" -> "Today ${fmt(today)} cups — good for hydration. Keep drinking enough water."
    "steps" -> "Today ${fmt(today)} steps — good for your health. Keep moving."
    "sleep" -> "Today's sleep meets your goal — good for recovery. Keep protecting rest."
    "reading" -> "Today's reading looks solid — good for focus. Keep the habit."
    else -> "Today's $title (${fmt(today)}) meets your goal — good for your health. Keep it up."
}

private fun goodLimitMessage(key: String, title: String, today: Double): String = when (key) {
    "coffee" -> "Today ${fmt(today)} cups — within your coffee limit. Good for sleep and steadier energy."
    "cigarettes" -> "Today ${fmt(today)} — staying at/near zero is much better for your health."
    "calls" -> "Today ${fmt(today)} calls — within a healthy pace. Good balance."
    "call_minutes" -> "Today ${fmt(today)} call minutes — within your limit. Nice balance."
    "messages" -> "Today ${fmt(today)} messages — within your limit. Good digital balance."
    "screen" -> "Today ${fmt(today)} min screen-on — within your limit. Better for eyes and sleep."
    else -> "Today's $title (${fmt(today)}) is within your limit — better for your health."
}
