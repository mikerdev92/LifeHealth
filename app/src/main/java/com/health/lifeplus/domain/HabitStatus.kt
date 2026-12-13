package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType
import java.time.LocalTime
import java.util.Locale
import kotlin.math.round

/** Where one habit stands today. */
enum class HabitState {
    /** Minimum or range goal reached. */
    DONE,
    /** Minimum goal, some logged, not reached yet. */
    IN_PROGRESS,
    /** Nothing logged today (goal habits). */
    NOT_STARTED,
    /** Maximum goal, at or under the limit. */
    WITHIN_LIMIT,
    /** Maximum goal passed, or above a range. */
    OVER,
    /** No goal: something logged today. */
    LOGGED,
    /** No goal: nothing logged today. */
    NOT_LOGGED,
}

/** Where one habit stands today (feeds the counts and summary). */
data class HabitToday(
    val itemId: Long,
    val state: HabitState,
    /** Maximum goal (a limit): "not started" means nothing logged, not a task to do. */
    val limit: Boolean,
)

/** A short, specific line: an action for today, something over the top, or a habit left behind. */
data class StatusNote(
    val itemId: Long,
    val iconKey: String,
    val colorKey: String,
    val title: String,
    val body: String,
    val tone: InsightTone,
    /** Which rule made it, e.g. "action.behind" (also picks the widget tip wording). */
    val kind: String = "",
    /** The template values ({title}, {remaining}, …) for other wordings of the same note. */
    val vars: Map<String, Any?> = emptyMap(),
)

data class TodayCounts(
    val done: Int,
    val inProgress: Int,
    val notStarted: Int,
    val over: Int,
)

/** Section titles and labels for the Insights page (from `insights.section.*`). */
data class InsightsLabels(
    val todayTitle: String,
    val countDone: String,
    val countInProgress: String,
    val countNotStarted: String,
    val countOver: String,
    val nextTitle: String,
    val nextSubtitle: String,
    val nextEmpty: String,
    val tooMuchTitle: String,
    val latelyTitle: String,
    val trendsTitle: String,
)

data class InsightsReport(
    val labels: InsightsLabels,
    val counts: TodayCounts,
    val summary: String,
    val hoursLeftText: String,
    val actions: List<StatusNote>,
    val tooMuch: List<StatusNote>,
    val lately: List<StatusNote>,
    val states: List<HabitToday>,
)

/**
 * Builds the detailed Insights page from the last 7 days ([week] ends today). Rules live
 * here; every sentence and threshold comes from [content] under `insights.*`.
 * Follows Details/INSIGHT_RULES.md: a missing day is not zero, limits are never suggested
 * upward, and nothing is a health score.
 */
fun buildInsightsReport(
    week: PeriodBundle,
    now: LocalTime,
    content: HealthContent,
    locale: Locale,
): InsightsReport {
    val plentyPercent = content.int("insights.thresholds.plentyPercent", 150)
    val nearLimitPercent = content.int("insights.thresholds.nearLimitPercent", 80)
    val gapDays = content.int("insights.thresholds.gapDays", 3)
    val missedOftenMaxMet = content.int("insights.thresholds.missedOftenMaxMet", 2)
    val missedOftenMinDays = content.int("insights.thresholds.missedOftenMinDays", 3)
    val paceStart = content.int("insights.thresholds.paceStartHour", 7)
    val paceEnd = content.int("insights.thresholds.paceEndHour", 22)
    val behindMargin = content.int("insights.thresholds.behindMarginPercent", 20) / 100.0
    val maxActions = content.int("insights.thresholds.maxActions", 5)

    val dayHours = now.hour + now.minute / 60.0
    val expectedShare = ((dayHours - paceStart) / (paceEnd - paceStart).coerceAtLeast(1)).coerceIn(0.0, 1.0)

    val rows = mutableListOf<HabitToday>()
    // Ranked actions: lower rank shows first.
    val actions = mutableListOf<Pair<Double, StatusNote>>()
    val tooMuch = mutableListOf<StatusNote>()
    val lately = mutableListOf<StatusNote>()

    week.items.forEach { stats ->
        val item = stats.item
        val today = stats.points.lastOrNull()
        val hasData = today?.hasData == true
        val total = if (hasData) today!!.total else 0.0
        val goal = item.goal
        val type = if (goal == null) GoalType.NONE else item.goalType
        val auto = item.builtInKey in AutoTrackedBuiltIns
        fun amount(value: Double) = formatMagnitude(value, item, locale)
        val percent = if (goal != null && goal > GOAL_EPSILON) round(total / goal * 100).toInt() else null
        val vars = mutableMapOf<String, Any?>(
            "title" to item.title,
            "value" to amount(total),
            "goal" to (goal?.let(::amount) ?: ""),
            "percent" to (percent ?: 0),
            "streak" to stats.streak,
        )
        fun note(path: String, tone: InsightTone, extra: Map<String, Any?> = emptyMap()) = StatusNote(
            itemId = item.id,
            iconKey = item.iconKey,
            colorKey = item.colorKey,
            title = content.text("insights.$path.title", vars + extra),
            body = content.text("insights.$path.body", vars + extra),
            tone = tone,
            kind = path,
            vars = vars + extra,
        )

        val state = when (type) {
            GoalType.NONE -> if (hasData) HabitState.LOGGED else HabitState.NOT_LOGGED
            GoalType.MAXIMUM -> when {
                !hasData -> HabitState.NOT_STARTED
                total > goal!! + GOAL_EPSILON -> HabitState.OVER
                else -> HabitState.WITHIN_LIMIT
            }
            GoalType.RANGE -> when {
                !hasData -> HabitState.NOT_STARTED
                item.goalMax != null && total > item.goalMax + GOAL_EPSILON -> HabitState.OVER
                total + GOAL_EPSILON >= goal!! -> HabitState.DONE
                else -> HabitState.IN_PROGRESS
            }
            GoalType.MINIMUM -> when {
                !hasData -> HabitState.NOT_STARTED
                total + GOAL_EPSILON >= goal!! -> HabitState.DONE
                else -> HabitState.IN_PROGRESS
            }
        }

        // --- Do next / too much (today) ---
        when (state) {
            HabitState.OVER -> {
                val limit = if (type == GoalType.RANGE) item.goalMax ?: goal!! else goal!!
                val extra = mapOf("over" to amount(total - limit), "goal" to amount(limit))
                actions += -1000.0 - (percent ?: 0) to note("action.overLimit", InsightTone.CAUTION, extra)
                tooMuch += note(
                    if (type == GoalType.RANGE) "over.range" else "over.limit",
                    InsightTone.CAUTION,
                    extra,
                )
            }
            HabitState.WITHIN_LIMIT -> if (percent != null && percent >= nearLimitPercent) {
                val extra = mapOf("left" to amount((goal!! - total).coerceAtLeast(0.0)))
                actions += -500.0 - percent to note("action.nearLimit", InsightTone.CAUTION, extra)
            }
            HabitState.IN_PROGRESS -> if (!auto) {
                val share = (percent ?: 0) / 100.0
                val extra = mapOf("remaining" to amount((goal!! - total).coerceAtLeast(0.0)))
                val paced = item.builtInKey != "sleep" && !item.duration
                val behind = paced && share < expectedShare - behindMargin
                actions += (if (behind) 0.0 else 200.0) + share * 100 to
                    note(if (behind) "action.behind" else "action.progress", InsightTone.NEUTRAL, extra)
            }
            HabitState.NOT_STARTED -> if (!auto && type != GoalType.MAXIMUM) {
                actions += 100.0 to note("action.notStarted", InsightTone.NEUTRAL)
            }
            HabitState.DONE -> if (type == GoalType.MINIMUM && percent != null && percent >= plentyPercent) {
                tooMuch += note("over.plenty", InsightTone.NEUTRAL)
            }
            else -> Unit
        }

        // --- Not done lately (last 7 days) ---
        if (!auto) {
            val dataDays = stats.points.count { it.hasData }
            val lastIndex = stats.points.indexOfLast { it.hasData }
            val daysSince = if (lastIndex < 0) null else stats.points.lastIndex - lastIndex
            val metDays = stats.points.count { it.hasData && dayMet(it.total, item) == true }
            when {
                dataDays == 0 -> lately += note(
                    "lately.none",
                    InsightTone.CAUTION,
                    mapOf("days" to stats.points.size),
                )
                daysSince != null && daysSince >= gapDays -> lately += note(
                    "lately.gap",
                    InsightTone.CAUTION,
                    mapOf("days" to daysSince),
                )
                type == GoalType.MINIMUM && dataDays >= missedOftenMinDays && metDays <= missedOftenMaxMet ->
                    lately += note(
                        "lately.missedOften",
                        InsightTone.CAUTION,
                        mapOf("met" to metDays, "days" to dataDays),
                    )
            }
        }

        rows += HabitToday(itemId = item.id, state = state, limit = type == GoalType.MAXIMUM)
    }

    val counts = TodayCounts(
        done = rows.count { it.state == HabitState.DONE || it.state == HabitState.WITHIN_LIMIT },
        inProgress = rows.count { it.state == HabitState.IN_PROGRESS },
        notStarted = rows.count { it.state == HabitState.NOT_STARTED && !it.limit },
        over = rows.count { it.state == HabitState.OVER },
    )
    // Goal habits that count today; a limit with nothing logged is left out (missing is not zero).
    val goalRows = rows.count {
        it.state != HabitState.LOGGED && it.state != HabitState.NOT_LOGGED &&
            !(it.limit && it.state == HabitState.NOT_STARTED)
    }
    val summary = when {
        goalRows == 0 -> content.text("insights.today.noGoals")
        counts.over > 0 -> content.text("insights.today.summaryOver", mapOf("over" to counts.over))
        counts.done == goalRows -> content.text("insights.today.allDone")
        else -> content.text(
            "insights.today.summary",
            mapOf("done" to counts.done, "total" to goalRows, "left" to goalRows - counts.done),
        )
    }
    val hoursLeft = (24 - dayHours).coerceAtLeast(0.0)
    fun t(key: String) = content.text("insights.section.$key")
    return InsightsReport(
        labels = InsightsLabels(
            todayTitle = t("today"),
            countDone = t("countDone"),
            countInProgress = t("countInProgress"),
            countNotStarted = t("countNotStarted"),
            countOver = t("countOver"),
            nextTitle = t("next"),
            nextSubtitle = t("nextSubtitle"),
            nextEmpty = t("nextEmpty"),
            tooMuchTitle = t("tooMuch"),
            latelyTitle = t("lately"),
            trendsTitle = t("trends"),
        ),
        counts = counts,
        summary = summary,
        hoursLeftText = content.text(
            "insights.today.hoursLeft",
            mapOf("hours" to formatPlain(hoursLeft, if (hoursLeft < 10) 1 else 0, locale)),
        ),
        actions = actions.sortedBy { it.first }.map { it.second }.take(maxActions),
        tooMuch = tooMuch,
        lately = lately,
        states = rows,
    )
}

/**
 * One sliding line for the launcher widget: today's top "Do next" actions joined, or an
 * all-clear line. [private] (widget locked) uses wordings with the habit name only, never an
 * amount, so the lock still hides every value (§14 Widget Privacy).
 */
fun buildTodayTip(report: InsightsReport, private: Boolean, content: HealthContent): String {
    val mode = if (private) "private" else "open"
    val tips = report.actions
        .take(content.int("insights.tip.maxTips", 3))
        .mapNotNull { note ->
            val kind = note.kind.removePrefix("action.")
            content.text("insights.tip.$mode.$kind", note.vars).takeIf { it.isNotBlank() }
        }
    if (tips.isNotEmpty()) return tips.joinToString(content.text("insights.tip.separator").ifEmpty { "   •   " })
    val hasGoals = report.states.any { it.state != HabitState.LOGGED && it.state != HabitState.NOT_LOGGED }
    return content.text(if (hasGoals) "insights.tip.allClear" else "insights.tip.noGoals")
}

/**
 * Met for "Not done lately": minimum/range as in the rules; a limit counts as kept when the
 * total stays at or under it. Null when the habit has no goal.
 */
private fun dayMet(total: Double, item: DashItem): Boolean? {
    val goal = item.goal ?: return null
    return when (item.goalType) {
        GoalType.NONE -> null
        GoalType.MINIMUM -> total + GOAL_EPSILON >= goal
        GoalType.MAXIMUM -> total <= goal + GOAL_EPSILON
        GoalType.RANGE -> total + GOAL_EPSILON >= goal && (item.goalMax == null || total <= item.goalMax + GOAL_EPSILON)
    }
}
