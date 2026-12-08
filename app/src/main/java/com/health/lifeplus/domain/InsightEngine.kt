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

fun buildInsights(bundle: PeriodBundle): List<InsightFinding> {
    val findings = mutableListOf<InsightFinding>()
    if (bundle.items.none { it.daysWithData > 0 }) {
        findings += InsightFinding(
            itemId = null,
            iconKey = "spark",
            colorKey = "coral",
            title = "Waiting on logs",
            body = "Log a few days on Today and Insights will compare your habits with the previous period.",
            tone = InsightTone.NEUTRAL,
        )
        return findings
    }

    bundle.items.forEach { stats ->
        val key = stats.item.builtInKey
        val title = stats.item.title
        when (stats.trendLabel) {
            TrendLabel.IMPROVING -> findings += InsightFinding(
                itemId = stats.item.id,
                iconKey = stats.item.iconKey,
                colorKey = stats.item.colorKey,
                title = "$title improving",
                body = stats.trendDetail,
                tone = InsightTone.POSITIVE,
            )
            TrendLabel.DECLINING -> findings += InsightFinding(
                itemId = stats.item.id,
                iconKey = stats.item.iconKey,
                colorKey = stats.item.colorKey,
                title = "$title needs attention",
                body = stats.trendDetail,
                tone = InsightTone.CAUTION,
            )
            TrendLabel.STABLE -> if (stats.daysWithData >= 3) {
                findings += InsightFinding(
                    itemId = stats.item.id,
                    iconKey = stats.item.iconKey,
                    colorKey = stats.item.colorKey,
                    title = "$title steady",
                    body = stats.trendDetail,
                    tone = InsightTone.NEUTRAL,
                )
            }
            TrendLabel.HIGHER, TrendLabel.LOWER -> findings += InsightFinding(
                itemId = stats.item.id,
                iconKey = stats.item.iconKey,
                colorKey = stats.item.colorKey,
                title = "$title changed",
                body = stats.trendDetail,
                tone = InsightTone.NEUTRAL,
            )
            TrendLabel.NOT_ENOUGH_DATA -> Unit
        }

        when (key) {
            "coffee" -> if (stats.average != null && stats.item.goal != null &&
                stats.item.goalType == GoalType.MAXIMUM &&
                stats.average > stats.item.goal + GOAL_EPSILON
            ) {
                findings += InsightFinding(
                    itemId = stats.item.id,
                    iconKey = "coffee",
                    colorKey = "coffee",
                    title = "Coffee above your goal",
                    body = "This period is above your coffee goal. If you want to stay within it, the later cups are the ones to skip.",
                    tone = InsightTone.CAUTION,
                )
            }
            "cigarettes" -> {
                val prev = stats.previousAverage
                val cur = stats.average
                if (cur != null && prev != null && cur < prev - GOAL_EPSILON) {
                    findings += InsightFinding(
                        itemId = stats.item.id,
                        iconKey = "cigarettes",
                        colorKey = "cigarettes",
                        title = "Cigarettes trending down",
                        body = "Your logged cigarettes are down compared with the previous period.",
                        tone = InsightTone.POSITIVE,
                    )
                }
                if (cur != null && stats.item.goal != null &&
                    stats.item.goalType == GoalType.MAXIMUM &&
                    cur > stats.item.goal + GOAL_EPSILON
                ) {
                    findings += InsightFinding(
                        itemId = stats.item.id,
                        iconKey = "cigarettes",
                        colorKey = "coral",
                        title = "Above your cigarette limit",
                        body = "This period is above the cigarette limit you set. Pause before the next one.",
                        tone = InsightTone.CAUTION,
                    )
                }
            }
            "sleep" -> if (stats.average != null && stats.item.goal != null &&
                stats.average + GOAL_EPSILON < stats.item.goal
            ) {
                findings += InsightFinding(
                    itemId = stats.item.id,
                    iconKey = "sleep",
                    colorKey = "sleep",
                    title = "Sleep below your goal",
                    body = "A steadier bedtime and winding down earlier can help you reach your personal sleep goal.",
                    tone = InsightTone.CAUTION,
                )
            }
            "water" -> if (stats.streak >= 3) {
                findings += InsightFinding(
                    itemId = stats.item.id,
                    iconKey = "water",
                    colorKey = "water",
                    title = "Hydration streak",
                    body = "You met your water goal for ${stats.streak} days in a row ending this period.",
                    tone = InsightTone.POSITIVE,
                )
            }
            "steps" -> if (stats.streak >= 3) {
                findings += InsightFinding(
                    itemId = stats.item.id,
                    iconKey = "steps",
                    colorKey = "steps",
                    title = "Steps streak",
                    body = "You hit your steps goal for ${stats.streak} days in a row.",
                    tone = InsightTone.POSITIVE,
                )
            }
        }
    }

    return findings
        .distinctBy { it.title + it.body }
        .take(8)
}
