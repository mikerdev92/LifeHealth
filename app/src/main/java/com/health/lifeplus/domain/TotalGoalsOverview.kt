package com.health.lifeplus.domain

import kotlin.math.roundToInt

enum class GoalPaceStatus {
    /** Under ~40% — needs immediate attention. */
    Critical,
    /** ~40–69% — still behind. */
    Behind,
    /** ~70–99% — nearly done. */
    OnTrack,
    /** 100% of tracked goals complete. */
    Complete,
    /** No active goals to measure. */
    Empty,
}

data class TotalGoalsOverview(
    val percent: Int,
    val metCount: Int,
    val totalCount: Int,
    val status: GoalPaceStatus,
    /** Habit to act on first, if any. */
    val focusTitle: String?,
    val focusBuiltInKey: String?,
    val focusKind: FocusKind?,
    val focusPercent: Int?,
) {
    enum class FocusKind {
        DoMore,
        CutBack,
    }
}

fun analyzeTotalGoals(items: List<PresentedItem>): TotalGoalsOverview {
    val goals = items.filter { it.hasGoal }
    if (goals.isEmpty()) {
        return TotalGoalsOverview(
            percent = 0,
            metCount = 0,
            totalCount = 0,
            status = GoalPaceStatus.Empty,
            focusTitle = null,
            focusBuiltInKey = null,
            focusKind = null,
            focusPercent = null,
        )
    }

    val fractions = goals.map { itemCompletionFraction(it) }
    val percent = (fractions.average() * 100.0).roundToInt().coerceIn(0, 100)
    val metCount = goals.count { it.met == true && !it.aboveGoal }
    val status = when {
        percent >= 100 && metCount == goals.size -> GoalPaceStatus.Complete
        percent >= 70 -> GoalPaceStatus.OnTrack
        percent >= 40 -> GoalPaceStatus.Behind
        else -> GoalPaceStatus.Critical
    }

    val over = goals
        .filter { it.aboveGoal }
        .maxByOrNull { it.percent ?: 0 }
    val behind = goals
        .filter { !it.aboveGoal && it.met != true }
        .minByOrNull { itemCompletionFraction(it) }

    val focus = over ?: behind
    val focusKind = when {
        focus == null -> null
        focus.aboveGoal -> TotalGoalsOverview.FocusKind.CutBack
        else -> TotalGoalsOverview.FocusKind.DoMore
    }

    return TotalGoalsOverview(
        percent = percent,
        metCount = metCount,
        totalCount = goals.size,
        status = status,
        focusTitle = focus?.title,
        focusBuiltInKey = focus?.builtInKey,
        focusKind = focusKind,
        focusPercent = focus?.percent,
    )
}

private fun itemCompletionFraction(item: PresentedItem): Float {
    if (!item.hasGoal) return 0f
    if (item.aboveGoal) return 0f
    if (item.met == true) return 1f
    return ((item.percent ?: 0).coerceIn(0, 100)) / 100f
}
