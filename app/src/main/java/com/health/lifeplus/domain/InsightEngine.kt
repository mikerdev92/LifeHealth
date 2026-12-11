package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType

data class InsightFinding(
    val itemId: Long?,
    val iconKey: String,
    val colorKey: String,
    val title: String,
    val body: String,
    val tone: InsightTone,
)

enum class InsightTone {
    POSITIVE,
    NEUTRAL,
    CAUTION,
}

/**
 * Insights page findings. The rules (when a finding applies) live here; every title and
 * sentence comes from [content] under `insights` in health_content.json.
 */
fun buildInsights(bundle: PeriodBundle, content: HealthContent): List<InsightFinding> {
    val findings = mutableListOf<InsightFinding>()
    if (bundle.items.none { it.daysWithData > 0 }) {
        findings += InsightFinding(
            itemId = null,
            iconKey = "spark",
            colorKey = "coral",
            title = content.text("insights.empty.title"),
            body = content.text("insights.empty.body"),
            tone = InsightTone.NEUTRAL,
        )
        return findings
    }

    bundle.items.forEach { stats ->
        val key = stats.item.builtInKey
        val vars = mapOf("title" to stats.item.title, "streak" to stats.streak)
        val reason = content.text("insights.trendReason.${stats.trendReason.key}", vars)
        fun trendFinding(path: String, tone: InsightTone) = InsightFinding(
            itemId = stats.item.id,
            iconKey = stats.item.iconKey,
            colorKey = stats.item.colorKey,
            title = content.text("insights.trend.$path.title", vars),
            body = reason,
            tone = tone,
        )
        when (stats.trendLabel) {
            TrendLabel.IMPROVING -> findings += trendFinding("improving", InsightTone.POSITIVE)
            TrendLabel.DECLINING -> findings += trendFinding("declining", InsightTone.CAUTION)
            TrendLabel.STABLE -> if (stats.daysWithData >= content.int("insights.trend.stable.minDays", 3)) {
                findings += trendFinding("stable", InsightTone.NEUTRAL)
            }
            TrendLabel.HIGHER, TrendLabel.LOWER -> findings += trendFinding("changed", InsightTone.NEUTRAL)
            TrendLabel.NOT_ENOUGH_DATA -> Unit
        }

        fun habitFinding(path: String, iconKey: String, colorKey: String, tone: InsightTone) = InsightFinding(
            itemId = stats.item.id,
            iconKey = iconKey,
            colorKey = colorKey,
            title = content.text("insights.habits.$path.title", vars),
            body = content.text("insights.habits.$path.body", vars),
            tone = tone,
        )
        val goal = stats.item.goal
        val avg = stats.average
        when (key) {
            "coffee" -> if (avg != null && goal != null && stats.item.goalType == GoalType.MAXIMUM &&
                avg > goal + GOAL_EPSILON
            ) {
                findings += habitFinding("coffee.overGoal", "coffee", "coffee", InsightTone.CAUTION)
            }
            "cigarettes" -> {
                val prev = stats.previousAverage
                if (avg != null && prev != null && avg < prev - GOAL_EPSILON) {
                    findings += habitFinding("cigarettes.trendingDown", "cigarettes", "cigarettes", InsightTone.POSITIVE)
                }
                if (avg != null && goal != null && stats.item.goalType == GoalType.MAXIMUM && avg > goal + GOAL_EPSILON) {
                    findings += habitFinding("cigarettes.overLimit", "cigarettes", "coral", InsightTone.CAUTION)
                }
            }
            "sleep" -> if (avg != null && goal != null && avg + GOAL_EPSILON < goal) {
                findings += habitFinding("sleep.belowGoal", "sleep", "sleep", InsightTone.CAUTION)
            }
            "water" -> if (stats.streak >= content.int("insights.habits.water.streak.minStreak", 3)) {
                findings += habitFinding("water.streak", "water", "water", InsightTone.POSITIVE)
            }
            "steps" -> if (stats.streak >= content.int("insights.habits.steps.streak.minStreak", 3)) {
                findings += habitFinding("steps.streak", "steps", "steps", InsightTone.POSITIVE)
            }
        }
    }

    return findings
        .filter { it.title.isNotBlank() }
        .distinctBy { it.title + it.body }
        .take(content.int("insights.maxFindings", 8))
}
