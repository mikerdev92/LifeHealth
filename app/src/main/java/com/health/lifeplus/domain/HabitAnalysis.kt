package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Per-habit analysis for the habit detail page (requirements §10–11).
 *
 * Everything here is a transparent rule over the user's own stored records: no score is
 * invented, missing days are kept apart from recorded zeros, and every finding says why.
 * All wording (verdicts, notes, timing advice, good / not good lists and sources) comes from
 * the `habitPage.*` rows of the text database, so it can be edited without touching code.
 */

/** One stored record with the clock time it was logged (when that time is meaningful). */
data class TimedRecord(
    val date: LocalDate,
    val time: LocalTime?,
    val value: Double,
)

enum class AnalysisRange(val days: Int) {
    WEEK(7),
    MONTH(30),
    QUARTER(90),
}

enum class Daypart(val startHour: Int, val endHour: Int) {
    NIGHT(0, 5),
    MORNING(5, 12),
    AFTERNOON(12, 17),
    EVENING(17, 21),
    LATE(21, 24),
    ;

    companion object {
        fun of(hour: Int): Daypart = entries.first { hour >= it.startHour && hour < it.endHour }
    }
}

data class WeekdayStat(
    val day: DayOfWeek,
    /** Days of this weekday inside the range (whether logged or not). */
    val occurrences: Int,
    val loggedDays: Int,
    val metDays: Int,
    val average: Double?,
    /** Sum of this weekday's daily completion (amount ÷ goal, capped at 100 %). */
    val completionSum: Double = 0.0,
) {
    /** Average daily completion on this weekday; unlogged days add 0 % (null until a day was logged). */
    val completion: Float? get() = if (loggedDays == 0) null else (completionSum / occurrences.coerceAtLeast(1)).toFloat()
}

data class DaypartStat(val part: Daypart, val count: Int, val share: Float)

data class AnalysisNote(val title: String, val body: String, val tone: InsightTone)

data class TimingAdvice(
    /** Short headline, e.g. "Morning to early afternoon". */
    val window: String,
    /** Why that window, from general guidance. */
    val why: String,
    /** What the user's own logs show (null when there is not enough timing data). */
    val yourPattern: String?,
)

data class HabitGuidance(
    /** Benefits of doing the habit (MINIMUM goals) or of keeping within the limit (MAXIMUM). */
    val good: List<String>,
    /** Effects of skipping (MINIMUM) or of overdoing (MAXIMUM). */
    val notGood: List<String>,
    val source: String,
)

data class HabitAnalysis(
    val item: DashItem,
    val range: AnalysisRange,
    val from: LocalDate,
    val to: LocalDate,
    val days: List<DayPoint>,
    val average: Double?,
    val previousAverage: Double?,
    val trend: TrendLabel,
    val trendPercent: Int?,
    val daysInRange: Int,
    val loggedDays: Int,
    val metDays: Int,
    val missDays: Int,
    /** Logged days past a limit (or above a range). */
    val overDays: Int = 0,
    val currentStreak: Int,
    val bestStreak: Int,
    val weekdays: List<WeekdayStat>,
    val bestWeekday: WeekdayStat?,
    val weakestWeekday: WeekdayStat?,
    /** Logs per clock hour (0–23), only from records whose time is when it really happened. */
    val hourCounts: IntArray,
    val dayparts: List<DaypartStat>,
    val typicalTime: LocalTime?,
    val verdictTitle: String,
    val verdictTone: InsightTone,
    val summary: String,
    val notes: List<AnalysisNote>,
    val timing: TimingAdvice,
    val guidance: HabitGuidance,
    val daypartLabels: Map<Daypart, String>,
) {
    val hasGoal: Boolean get() = item.goal != null && item.goalType != GoalType.NONE

    /**
     * Average of every day's completion % (amount ÷ goal, capped at 100 %) over the range,
     * e.g. 25 % yesterday and 25 % today over 7 days → (25 + 25) / 7 = 7 %. Unlogged days add 0 %.
     */
    val completionRate: Float? get() =
        if (!hasGoal) null else (days.sumOf { it.completion ?: 0.0 } / daysInRange.coerceAtLeast(1)).toFloat()

    val loggedRate: Float get() = loggedDays.toFloat() / daysInRange.coerceAtLeast(1)

    val timedSamples: Int get() = hourCounts.sum()
}

fun buildHabitAnalysis(
    item: DashItem,
    records: List<TimedRecord>,
    range: AnalysisRange,
    today: LocalDate,
    locale: Locale,
    content: HealthContent,
): HabitAnalysis {
    val to = today
    val from = today.minusDays(range.days - 1L)
    val (prevFrom, prevTo) = previousBounds(from, to)
    val byDay = records.groupBy({ it.date }, { it.value })
    val spec = GoalSpec(item.goalType, item.goal, item.goalMax)

    fun pointsFor(start: LocalDate, end: LocalDate): List<DayPoint> =
        generateSequence(start) { d -> d.plusDays(1).takeIf { !it.isAfter(end) } }.map { day ->
            val total = dayTotal(byDay[day].orEmpty(), item.aggregation)
            val goal = goalSnapshot(total, spec)
            DayPoint(day, total.hasData, total.total, goal.met, dayFraction(total, spec), over = goal.aboveGoal)
        }.toList()

    val days = pointsFor(from, to)
    val previous = pointsFor(prevFrom, prevTo)
    val logged = days.filter { it.hasData }
    val average = logged.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
    val previousAverage = previous.filter { it.hasData }.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
    val metDays = logged.count { it.met == true }
    val missDays = logged.count { it.met == false }
    val overDays = logged.count { it.over }
    val hasGoal = item.goal != null && item.goalType != GoalType.NONE
    val trend = trendFor(average, previousAverage, item.goalType, logged.size)
    val pct = trendPercent(average, previousAverage)

    // Streaks count goal-met days (or logged days when there is no goal). Today still open
    // does not break the current streak.
    fun counts(p: DayPoint) = p.hasData && (!hasGoal || p.met == true)
    var current = 0
    for ((i, p) in days.asReversed().withIndex()) {
        if (counts(p)) current++ else if (i == 0 && p.date == today && !p.hasData) continue else break
    }
    var best = 0
    var run = 0
    days.forEach { p -> if (counts(p)) { run++; best = maxOf(best, run) } else run = 0 }

    val weekdays = DayOfWeek.entries.map { dow ->
        val those = days.filter { it.date.dayOfWeek == dow }
        val withData = those.filter { it.hasData }
        WeekdayStat(
            day = dow,
            occurrences = those.size,
            loggedDays = withData.size,
            metDays = withData.count { it.met == true },
            average = withData.takeIf { it.isNotEmpty() }?.map { it.total }?.average(),
            completionSum = those.sumOf { it.completion ?: 0.0 },
        )
    }
    val ranked = weekdays.filter { it.loggedDays > 0 && it.occurrences > 0 }
    val score: (WeekdayStat) -> Double = { w ->
        if (hasGoal) (w.completion ?: 0f).toDouble() else w.loggedDays.toDouble() / w.occurrences
    }
    val bestWeekday = ranked.maxByOrNull(score)
    val weakestWeekday = ranked.minByOrNull(score)?.takeIf { bestWeekday != null && score(it) < score(bestWeekday) }

    val timed = records.filter { it.time != null && !it.date.isBefore(from) && !it.date.isAfter(to) }
    val hourCounts = IntArray(24)
    timed.forEach { hourCounts[it.time!!.hour]++ }
    val totalTimed = hourCounts.sum()
    val dayparts = Daypart.entries.map { part ->
        val c = (part.startHour until part.endHour).sumOf { hourCounts[it] }
        DaypartStat(part, c, if (totalTimed == 0) 0f else c.toFloat() / totalTimed)
    }
    val firstTimes = timed.groupBy { it.date }.values.mapNotNull { list -> list.mapNotNull { it.time }.minOrNull() }
    val typicalTime = firstTimes.takeIf { it.size >= 2 }?.sorted()?.let { it[it.size / 2] }

    // A limit's headline judges staying within it (not over); goal met (100 %) is shown separately.
    val judgedDays = if (item.goalType == GoalType.MAXIMUM) logged.size - overDays else metDays
    val (verdictTitle, verdictTone) = verdict(content, item, hasGoal, days.size, logged.size, judgedDays, trend)
    val guidance = guidanceFor(content, item)
    val timing = timingFor(content, typicalTime, dayparts, totalTimed, locale, item)
    val notes = buildNotes(
        content = content,
        item = item,
        hasGoal = hasGoal,
        days = days,
        logged = logged,
        metDays = metDays,
        trend = trend,
        pct = pct,
        bestWeekday = bestWeekday,
        weakestWeekday = weakestWeekday,
        firstTimesByDay = timed.groupBy { it.date }.mapValues { (_, l) -> l.mapNotNull { it.time }.min() },
        locale = locale,
    )
    val summary = summaryFor(content, item, hasGoal, days.size, logged.size, metDays, average, locale)

    return HabitAnalysis(
        item = item,
        range = range,
        from = from,
        to = to,
        days = days,
        average = average,
        previousAverage = previousAverage,
        trend = trend,
        trendPercent = pct,
        daysInRange = days.size,
        loggedDays = logged.size,
        metDays = metDays,
        missDays = missDays,
        overDays = overDays,
        currentStreak = current,
        bestStreak = best,
        weekdays = weekdays,
        bestWeekday = bestWeekday,
        weakestWeekday = weakestWeekday,
        hourCounts = hourCounts,
        dayparts = dayparts,
        typicalTime = typicalTime,
        verdictTitle = verdictTitle,
        verdictTone = verdictTone,
        summary = summary,
        notes = notes,
        timing = timing,
        guidance = guidance,
        daypartLabels = Daypart.entries.associateWith { daypartName(content, it) },
    )
}

private fun trendFor(current: Double?, previous: Double?, goalType: GoalType, logged: Int): TrendLabel {
    if (current == null || previous == null || logged < 3) return TrendLabel.NOT_ENOUGH_DATA
    val change = if (abs(previous) <= GOAL_EPSILON) {
        if (abs(current) <= GOAL_EPSILON) 0.0 else 1.0 * (if (current > previous) 1 else -1)
    } else {
        (current - previous) / abs(previous)
    }
    if (abs(change) <= 0.10) return TrendLabel.STABLE
    val rising = change > 0
    return when (goalType) {
        GoalType.MINIMUM -> if (rising) TrendLabel.IMPROVING else TrendLabel.DECLINING
        GoalType.MAXIMUM -> if (rising) TrendLabel.DECLINING else TrendLabel.IMPROVING
        else -> if (rising) TrendLabel.HIGHER else TrendLabel.LOWER
    }
}

private fun verdict(
    content: HealthContent,
    item: DashItem,
    hasGoal: Boolean,
    days: Int,
    logged: Int,
    met: Int,
    trend: TrendLabel,
): Pair<String, InsightTone> {
    val v = "habitPage.verdict"
    if (logged == 0) return content.text("$v.noRecords") to InsightTone.NEUTRAL
    if (logged < 3) return content.text("$v.starting") to InsightTone.NEUTRAL
    if (!hasGoal) return content.text("$v.noGoal") to InsightTone.NEUTRAL
    val onTrack = content.number("$v.onTrackRate", 0.8)
    val gettingThere = content.number("$v.gettingThereRate", 0.5)
    // For a limit (MAXIMUM), only logged days can be judged; use them for the headline.
    val judged = if (item.goalType == GoalType.MAXIMUM) met.toDouble() / logged else met.toDouble() / days
    return when {
        judged >= onTrack -> content.text(if (item.goalType == GoalType.MAXIMUM) "$v.withinLimit" else "$v.onTrack") to InsightTone.POSITIVE
        judged >= gettingThere && trend != TrendLabel.DECLINING -> content.text("$v.gettingThere") to InsightTone.NEUTRAL
        trend == TrendLabel.IMPROVING -> content.text("$v.improving") to InsightTone.POSITIVE
        else -> content.text("$v.needsAttention") to InsightTone.CAUTION
    }
}

private fun dayWord(content: HealthContent, n: Int): String =
    content.text(if (n == 1) "habitPage.summary.dayOne" else "habitPage.summary.dayMany")

private fun summaryFor(
    content: HealthContent,
    item: DashItem,
    hasGoal: Boolean,
    days: Int,
    logged: Int,
    met: Int,
    average: Double?,
    locale: Locale,
): String {
    val vars = mapOf(
        "title" to item.title,
        "days" to days,
        "logged" to logged,
        "met" to met,
        "avg" to (average?.let { formatMagnitude(it, item, locale) } ?: "—"),
        "dayWord" to dayWord(content, met),
        "goalPhrase" to goalPhrase(content, item, locale),
    )
    if (logged == 0) return content.text("habitPage.summary.empty", vars)
    val base = content.text("habitPage.summary.logged", vars)
    return if (hasGoal) base + content.text("habitPage.summary.goal", vars) else base
}

private fun goalPhrase(content: HealthContent, item: DashItem, locale: Locale): String {
    val p = "habitPage.goalPhrase"
    val goal = item.goal ?: return content.text("$p.none")
    val vars = mapOf("goal" to formatMagnitude(goal, item, locale))
    return when (item.goalType) {
        GoalType.MINIMUM -> content.text("$p.minimum", vars)
        GoalType.MAXIMUM -> content.text(if (goal <= GOAL_EPSILON) "$p.maximumZero" else "$p.maximum", vars)
        GoalType.RANGE -> content.text("$p.range", vars)
        GoalType.NONE -> content.text("$p.none", vars)
    }
}

private fun buildNotes(
    content: HealthContent,
    item: DashItem,
    hasGoal: Boolean,
    days: List<DayPoint>,
    logged: List<DayPoint>,
    metDays: Int,
    trend: TrendLabel,
    pct: Int?,
    bestWeekday: WeekdayStat?,
    weakestWeekday: WeekdayStat?,
    firstTimesByDay: Map<LocalDate, LocalTime>,
    locale: Locale,
): List<AnalysisNote> {
    val n = "habitPage.notes"
    val notes = mutableListOf<AnalysisNote>()
    fun note(key: String, tone: InsightTone, vars: Map<String, Any?>) {
        val title = content.text("$n.$key.title", vars)
        if (title.isNotBlank()) notes += AnalysisNote(title, content.text("$n.$key.body", vars), tone)
    }
    val base = mapOf<String, Any?>("title" to item.title, "days" to days.size)
    if (logged.size < 3) {
        note("notEnoughData", InsightTone.NEUTRAL, base)
        return notes
    }
    val change = when {
        pct == null -> content.text("$n.changeUnknown")
        pct >= 0 -> content.text("$n.changeUp", mapOf("pct" to pct))
        else -> content.text("$n.changeDown", mapOf("pct" to -pct))
    }
    val withChange = base + ("change" to change)
    when (trend) {
        TrendLabel.IMPROVING -> note("improving", InsightTone.POSITIVE, withChange)
        TrendLabel.DECLINING -> note("declining", InsightTone.CAUTION, withChange)
        TrendLabel.STABLE -> note("stable", InsightTone.NEUTRAL, withChange)
        TrendLabel.HIGHER -> note("higher", InsightTone.NEUTRAL, withChange)
        TrendLabel.LOWER -> note("lower", InsightTone.NEUTRAL, withChange)
        TrendLabel.NOT_ENOUGH_DATA -> note("noPrevious", InsightTone.NEUTRAL, withChange)
    }

    val missing = days.size - logged.size
    if (missing >= days.size / 3 && missing > 1) {
        note("missingDays", InsightTone.NEUTRAL, base + ("missing" to missing))
    }

    if (bestWeekday != null && weakestWeekday != null && bestWeekday.day != weakestWeekday.day) {
        val vars = base + mapOf(
            "best" to bestWeekday.day.getDisplayName(TextStyle.FULL, locale),
            "weak" to weakestWeekday.day.getDisplayName(TextStyle.FULL, locale),
            "bestMet" to bestWeekday.metDays,
            "bestCount" to bestWeekday.occurrences,
            "weakMet" to weakestWeekday.metDays,
            "weakCount" to weakestWeekday.occurrences,
        )
        note(if (hasGoal) "strongDay" else "regularDay", InsightTone.NEUTRAL, vars)
    }

    // Early vs late: for goals you build up (MINIMUM), does starting before noon help?
    if (hasGoal && item.goalType == GoalType.MINIMUM && firstTimesByDay.size >= 4) {
        val early = logged.filter { firstTimesByDay[it.date]?.isBefore(LocalTime.NOON) == true }
        val late = logged.filter { val t = firstTimesByDay[it.date]; t != null && !t.isBefore(LocalTime.NOON) }
        if (early.size >= 2 && late.size >= 2) {
            val earlyRate = early.count { it.met == true } * 100 / early.size
            val lateRate = late.count { it.met == true } * 100 / late.size
            val vars = base + mapOf("earlyRate" to earlyRate, "lateRate" to lateRate)
            if (earlyRate - lateRate >= 20) {
                note("earlyPays", InsightTone.POSITIVE, vars)
            } else if (lateRate - earlyRate >= 20) {
                note("lateWorks", InsightTone.NEUTRAL, vars)
            }
        }
    }

    if (hasGoal) {
        val rate = metDays * 100 / days.size
        if (rate >= content.int("$n.consistency.minRate", 80)) {
            note("consistency", InsightTone.POSITIVE, base + ("rate" to rate))
        } else if (item.goalType == GoalType.MAXIMUM) {
            val over = logged.count { it.over }
            if (over > 0) note("overLimit", InsightTone.CAUTION, base + mapOf("over" to over, "dayWord" to dayWord(content, over)))
        }
    }
    return notes
}

private fun timingFor(
    content: HealthContent,
    typical: LocalTime?,
    dayparts: List<DaypartStat>,
    timedSamples: Int,
    locale: Locale,
    item: DashItem,
): TimingAdvice {
    val section = content.habitSection(item.builtInKey, item.goalType == GoalType.MAXIMUM)
    val yours = if (timedSamples < 3) {
        null
    } else {
        val top = dayparts.maxBy { it.count }
        val mostly = content.text(
            "habitPage.pattern.mostly",
            mapOf("daypart" to daypartName(content, top.part), "share" to (top.share * 100).roundToInt()),
        )
        val typicalText = typical?.let {
            content.text("habitPage.pattern.typical", mapOf("time" to formatClock(it, locale)))
        }.orEmpty()
        mostly + typicalText
    }
    return TimingAdvice(content.text("$section.timing.window"), content.text("$section.timing.why"), yours)
}

fun daypartName(content: HealthContent, part: Daypart): String =
    content.text("habitPage.dayparts.${part.name}").ifBlank { part.name.lowercase() }

fun formatClock(time: LocalTime, locale: Locale): String =
    java.time.format.DateTimeFormatter.ofPattern("h:mm a", locale).format(time)

private fun guidanceFor(content: HealthContent, item: DashItem): HabitGuidance {
    val section = content.habitSection(item.builtInKey, item.goalType == GoalType.MAXIMUM)
    return HabitGuidance(
        good = content.texts("$section.good"),
        notGood = content.texts("$section.notGood"),
        source = content.text("$section.source"),
    )
}
