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
 * The "good / not good" guidance comes from public-health sources named in [HabitGuidance.source].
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
) {
    /** Share of this weekday's days that met the goal (null until a day was logged). */
    val completion: Float? get() = if (loggedDays == 0) null else metDays.toFloat() / occurrences.coerceAtLeast(1)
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
) {
    val hasGoal: Boolean get() = item.goal != null && item.goalType != GoalType.NONE

    /** Share of days in the range that met the goal (missing days count as not met). */
    val completionRate: Float? get() = if (!hasGoal) null else metDays.toFloat() / daysInRange.coerceAtLeast(1)

    val loggedRate: Float get() = loggedDays.toFloat() / daysInRange.coerceAtLeast(1)

    val timedSamples: Int get() = hourCounts.sum()
}

fun buildHabitAnalysis(
    item: DashItem,
    records: List<TimedRecord>,
    range: AnalysisRange,
    today: LocalDate,
    locale: Locale,
): HabitAnalysis {
    val to = today
    val from = today.minusDays(range.days - 1L)
    val (prevFrom, prevTo) = previousBounds(from, to)
    val byDay = records.groupBy({ it.date }, { it.value })
    val spec = GoalSpec(item.goalType, item.goal, item.goalMax)

    fun pointsFor(start: LocalDate, end: LocalDate): List<DayPoint> =
        generateSequence(start) { d -> d.plusDays(1).takeIf { !it.isAfter(end) } }.map { day ->
            val total = dayTotal(byDay[day].orEmpty(), item.aggregation)
            DayPoint(day, total.hasData, total.total, goalSnapshot(total, spec).met)
        }.toList()

    val days = pointsFor(from, to)
    val previous = pointsFor(prevFrom, prevTo)
    val logged = days.filter { it.hasData }
    val average = logged.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
    val previousAverage = previous.filter { it.hasData }.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
    val metDays = logged.count { it.met == true }
    val missDays = logged.count { it.met == false }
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

    val (verdictTitle, verdictTone) = verdict(item, hasGoal, days.size, logged.size, metDays, trend)
    val guidance = guidanceFor(item)
    val timing = timingFor(item, typicalTime, dayparts, totalTimed, locale)
    val notes = buildNotes(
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
    val summary = summaryFor(item, hasGoal, days.size, logged.size, metDays, average, locale)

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
    item: DashItem,
    hasGoal: Boolean,
    days: Int,
    logged: Int,
    met: Int,
    trend: TrendLabel,
): Pair<String, InsightTone> {
    if (logged == 0) return "No records yet" to InsightTone.NEUTRAL
    if (logged < 3) return "Just getting started" to InsightTone.NEUTRAL
    if (!hasGoal) return "Tracking well" to InsightTone.NEUTRAL
    val rate = met.toFloat() / days
    // For a limit (MAXIMUM), only logged days can be judged; use them for the headline.
    val judged = if (item.goalType == GoalType.MAXIMUM) met.toFloat() / logged else rate
    return when {
        judged >= 0.8f -> (if (item.goalType == GoalType.MAXIMUM) "Within your limit" else "On track") to InsightTone.POSITIVE
        judged >= 0.5f && trend != TrendLabel.DECLINING -> "Getting there" to InsightTone.NEUTRAL
        trend == TrendLabel.IMPROVING -> "Improving" to InsightTone.POSITIVE
        else -> "Needs attention" to InsightTone.CAUTION
    }
}

private fun summaryFor(
    item: DashItem,
    hasGoal: Boolean,
    days: Int,
    logged: Int,
    met: Int,
    average: Double?,
    locale: Locale,
): String {
    if (logged == 0) {
        return "There are no ${item.title} records in the last $days days. Log it on Today and this page will " +
            "show when you do it, how often you reach your goal, and what to adjust."
    }
    val avg = average?.let { formatMagnitude(it, item, locale) } ?: "—"
    val base = "You logged ${item.title} on $logged of the last $days days, averaging $avg on those days."
    if (!hasGoal) return base
    val goalText = goalPhrase(item, locale)
    return "$base You $goalText on $met ${if (met == 1) "day" else "days"}."
}

private fun goalPhrase(item: DashItem, locale: Locale): String {
    val goal = item.goal ?: return "met your goal"
    val g = formatMagnitude(goal, item, locale)
    return when (item.goalType) {
        GoalType.MINIMUM -> "reached $g"
        GoalType.MAXIMUM -> if (goal <= GOAL_EPSILON) "stayed at zero" else "stayed at or under $g"
        GoalType.RANGE -> "landed in your target range"
        GoalType.NONE -> "met your goal"
    }
}

private fun buildNotes(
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
    val notes = mutableListOf<AnalysisNote>()
    val title = item.title
    if (logged.size < 3) {
        notes += AnalysisNote(
            "Not enough data yet",
            "Patterns become reliable after about a week of logs. Each day you record makes this analysis sharper.",
            InsightTone.NEUTRAL,
        )
        return notes
    }
    val trendNote = when (trend) {
        TrendLabel.IMPROVING -> AnalysisNote(
            "Trending the right way",
            "Your daily average moved ${pctText(pct)} compared with the previous ${days.size} days — in the direction your goal asks for.",
            InsightTone.POSITIVE,
        )
        TrendLabel.DECLINING -> AnalysisNote(
            "Slipping compared with before",
            "Your daily average moved ${pctText(pct)} compared with the previous ${days.size} days, away from your goal.",
            InsightTone.CAUTION,
        )
        TrendLabel.STABLE -> AnalysisNote(
            "Steady",
            "Your average stayed within 10% of the previous ${days.size} days.",
            InsightTone.NEUTRAL,
        )
        TrendLabel.HIGHER, TrendLabel.LOWER -> AnalysisNote(
            if (trend == TrendLabel.HIGHER) "Higher than before" else "Lower than before",
            "Your average moved ${pctText(pct)} compared with the previous ${days.size} days.",
            InsightTone.NEUTRAL,
        )
        TrendLabel.NOT_ENOUGH_DATA -> AnalysisNote(
            "No earlier period to compare",
            "Keep logging; once the previous ${days.size} days have records, the trend will show here.",
            InsightTone.NEUTRAL,
        )
    }
    notes += trendNote

    val missing = days.size - logged.size
    if (missing >= days.size / 3 && missing > 1) {
        notes += AnalysisNote(
            "$missing days without a record",
            "Days with no record are not counted as zero. If you did $title but did not log it, the real picture may be better than shown.",
            InsightTone.NEUTRAL,
        )
    }

    if (bestWeekday != null && weakestWeekday != null && bestWeekday.day != weakestWeekday.day) {
        val bestName = bestWeekday.day.getDisplayName(TextStyle.FULL, locale)
        val weakName = weakestWeekday.day.getDisplayName(TextStyle.FULL, locale)
        notes += if (hasGoal) {
            AnalysisNote(
                "$bestName is your strongest day",
                "You met the goal on ${bestWeekday.metDays} of ${bestWeekday.occurrences} ${bestName}s, " +
                    "but only ${weakestWeekday.metDays} of ${weakestWeekday.occurrences} ${weakName}s. " +
                    "Plan ahead for $weakName — a reminder or a fixed slot helps most there.",
                InsightTone.NEUTRAL,
            )
        } else {
            AnalysisNote(
                "Most regular on $bestName",
                "You log $title most often on $bestName and least on $weakName.",
                InsightTone.NEUTRAL,
            )
        }
    }

    // Early vs late: for goals you build up (MINIMUM), does starting before noon help?
    if (hasGoal && item.goalType == GoalType.MINIMUM && firstTimesByDay.size >= 4) {
        val early = logged.filter { firstTimesByDay[it.date]?.isBefore(LocalTime.NOON) == true }
        val late = logged.filter { val t = firstTimesByDay[it.date]; t != null && !t.isBefore(LocalTime.NOON) }
        if (early.size >= 2 && late.size >= 2) {
            val earlyRate = early.count { it.met == true } * 100 / early.size
            val lateRate = late.count { it.met == true } * 100 / late.size
            if (earlyRate - lateRate >= 20) {
                notes += AnalysisNote(
                    "Starting early pays off",
                    "On days you started before noon you reached the goal $earlyRate% of the time, versus $lateRate% when you started later.",
                    InsightTone.POSITIVE,
                )
            } else if (lateRate - earlyRate >= 20) {
                notes += AnalysisNote(
                    "Later starts work for you",
                    "On days you started after noon you reached the goal $lateRate% of the time, versus $earlyRate% for morning starts.",
                    InsightTone.NEUTRAL,
                )
            }
        }
    }

    if (hasGoal) {
        val rate = metDays * 100 / days.size
        if (rate >= 80) {
            notes += AnalysisNote(
                "Strong consistency",
                "You met the goal on $rate% of days. Consistency matters more than any single day.",
                InsightTone.POSITIVE,
            )
        } else if (item.goalType == GoalType.MAXIMUM) {
            val over = logged.count { it.met == false }
            if (over > 0) {
                notes += AnalysisNote(
                    "Over the limit on $over ${if (over == 1) "day" else "days"}",
                    "Look at the times below to spot when it tends to happen, and plan an alternative for that moment.",
                    InsightTone.CAUTION,
                )
            }
        }
    }
    return notes
}

private fun pctText(pct: Int?): String = when {
    pct == null -> "noticeably"
    pct >= 0 -> "up $pct%"
    else -> "down ${-pct}%"
}

private fun timingFor(
    item: DashItem,
    typical: LocalTime?,
    dayparts: List<DaypartStat>,
    timedSamples: Int,
    locale: Locale,
): TimingAdvice {
    val general = generalTiming(item)
    val yours = if (timedSamples < 3) {
        null
    } else {
        val top = dayparts.maxBy { it.count }
        val share = (top.share * 100).roundToInt()
        val typicalText = typical?.let { " Your first log of the day is usually around ${formatClock(it, locale)}." }.orEmpty()
        "You do it mostly in the ${daypartName(top.part)} ($share% of logs).$typicalText"
    }
    return TimingAdvice(general.first, general.second, yours)
}

fun daypartName(part: Daypart): String = when (part) {
    Daypart.NIGHT -> "night"
    Daypart.MORNING -> "morning"
    Daypart.AFTERNOON -> "afternoon"
    Daypart.EVENING -> "evening"
    Daypart.LATE -> "late evening"
}

fun formatClock(time: LocalTime, locale: Locale): String =
    java.time.format.DateTimeFormatter.ofPattern("h:mm a", locale).format(time)

private fun generalTiming(item: DashItem): Pair<String, String> = when (item.builtInKey) {
    "water" -> "Through the day, starting at waking" to
        "Have a glass soon after you wake up, then spread the rest across the day — with meals and between them. " +
        "Ease off in the last hour before bed so you are not woken up at night."
    "coffee" -> "Morning to early afternoon — finish by 2 PM" to
        "Caffeine stays in the body for many hours (about half is still there after 5 hours), so coffee after mid-afternoon " +
        "can delay sleep and make it lighter. Waiting an hour after waking is a common way to keep the morning cup effective."
    "cigarettes" -> "There is no safe time — the goal is zero" to
        "Every cigarette you skip helps. Use the time-of-day chart to spot your trigger moments and plan a replacement " +
        "for them: a short walk, a glass of water, or a call. Free help is available from national quit lines."
    "steps" -> "Morning, and a short walk after meals" to
        "A brisk walk in the morning boosts energy, and 10–15 minutes of walking after a meal helps the body handle " +
        "blood sugar. Breaking long sitting periods with short walks counts too."
    "sleep" -> "Same bedtime and wake time every day" to
        "Adults do best with 7–9 hours. Keeping the same schedule on weekdays and weekends steadies the body clock; " +
        "dim lights and put screens away about an hour before bed."
    "reading" -> "Evening wind-down, or a fixed daily break" to
        "A quiet reading slot before bed (ideally on paper or with a warm screen) helps you switch off. Tying it to an " +
        "existing routine — after dinner, on the commute — makes it stick."
    "screen" -> "Short sessions, none in the hour before bed" to
        "Follow the 20-20-20 rule: every 20 minutes, look at something 20 feet away for 20 seconds. Screens late in the " +
        "evening delay sleep, so keep the last hour screen-free."
    "calls", "call_minutes", "messages" -> "Batched into set times" to
        "Checking and replying in a few planned blocks causes fewer interruptions than reacting all day. Keep the hour " +
        "before bed and meal times phone-free."
    else -> when (item.goalType) {
        GoalType.MAXIMUM -> "Plan the moments it usually happens" to
            "Limits are easier to keep when you know your trigger times. Use the chart above to see when it happens most, " +
            "and decide in advance what you will do instead."
        else -> "A fixed time tied to a routine" to
            "Habits stick best when they follow something you already do every day — after breakfast, after work, before bed. " +
            "Pick one slot and set a reminder for it."
    }
}

private fun guidanceFor(item: DashItem): HabitGuidance = when (item.builtInKey) {
    "water" -> HabitGuidance(
        good = listOf(
            "Keeps you hydrated, which supports energy, focus and mood",
            "Helps digestion and regular bowel movements",
            "Supports kidney function and body-temperature control",
        ),
        notGood = listOf(
            "Too little can cause tiredness, headaches and poorer concentration",
            "Dark urine and thirst are early signs of not drinking enough",
            "Very large amounts in a short time are not helpful either — spread it out",
        ),
        source = "NHS Eatwell Guide (6–8 glasses a day); EFSA dietary reference values for water",
    )
    "coffee" -> HabitGuidance(
        good = listOf(
            "Up to about 400 mg caffeine a day (≈ 4 cups of brewed coffee) is considered safe for most healthy adults",
            "A morning cup can improve alertness and reaction time",
            "Staying within your limit protects sleep quality",
        ),
        notGood = listOf(
            "Too much can cause jitters, a racing heart, anxiety and upset stomach",
            "Caffeine late in the day delays sleep and makes it lighter",
            "Lower limits apply in pregnancy and for some health conditions — check with a professional",
        ),
        source = "U.S. FDA caffeine guidance (400 mg/day); EFSA scientific opinion on caffeine safety",
    )
    "cigarettes" -> HabitGuidance(
        good = listOf(
            "Within 20 minutes of not smoking, heart rate and blood pressure start to fall",
            "Within weeks, circulation and lung function improve",
            "Quitting lowers the risk of heart disease, stroke, lung disease and many cancers",
        ),
        notGood = listOf(
            "There is no safe level of smoking — even a few cigarettes a day raise heart-disease risk",
            "Smoking damages nearly every organ in the body",
            "Second-hand smoke harms the people around you",
        ),
        source = "WHO tobacco fact sheet; CDC — Health effects of cigarette smoking",
    )
    "steps" -> HabitGuidance(
        good = listOf(
            "Regular walking supports heart health, blood pressure and blood sugar",
            "Improves mood and sleep, and helps manage weight",
            "Studies link roughly 7,000–8,000+ steps a day with lower health risks in adults",
        ),
        notGood = listOf(
            "Long periods of sitting are linked with higher heart and metabolic risk",
            "Low activity can lower energy and worsen sleep",
            "Build up gradually if you are increasing a lot — sudden jumps can strain joints",
        ),
        source = "WHO physical activity guidelines (150+ min/week); JAMA Network Open 2021 step-count study",
    )
    "sleep" -> HabitGuidance(
        good = listOf(
            "7–9 hours supports memory, focus and emotional balance",
            "Good sleep helps the immune system and body recovery",
            "Regular sleep supports healthy appetite and weight",
        ),
        notGood = listOf(
            "Short sleep lowers attention and reaction time the next day",
            "Ongoing short sleep is linked with higher risk of heart disease, diabetes and low mood",
            "Irregular bed and wake times can upset the body clock even with enough hours",
        ),
        source = "American Academy of Sleep Medicine / Sleep Research Society consensus; CDC sleep guidance",
    )
    "reading" -> HabitGuidance(
        good = listOf(
            "Keeps the mind active and supports focus and vocabulary",
            "A calm reading routine helps you wind down and relax",
            "Swapping screen time for a book before bed can help sleep",
        ),
        notGood = listOf(
            "Skipping it is not harmful in itself, but you miss a simple way to relax",
            "Reading in poor light or for long stretches can tire the eyes — take breaks",
        ),
        source = "General wellbeing guidance; American Academy of Ophthalmology (eye breaks)",
    )
    "screen" -> HabitGuidance(
        good = listOf(
            "Less screen time leaves more time for movement, sleep and people",
            "Regular breaks reduce eye strain and dry eyes",
            "Screen-free evenings help you fall asleep sooner",
        ),
        notGood = listOf(
            "Long sessions can cause eye strain, headaches and neck or back tension",
            "Screens late at night delay sleep",
            "Heavy use can crowd out activity and rest",
        ),
        source = "American Academy of Ophthalmology (20-20-20 rule); sleep-hygiene guidance from the CDC",
    )
    "calls", "call_minutes", "messages" -> HabitGuidance(
        good = listOf(
            "Staying in touch with people supports wellbeing",
            "Keeping it within your limit means fewer interruptions and better focus",
        ),
        notGood = listOf(
            "Constant notifications break concentration and can raise stress",
            "Late-night messaging can cut into sleep",
        ),
        source = "General digital-wellbeing guidance",
    )
    else -> when (item.goalType) {
        GoalType.MAXIMUM -> HabitGuidance(
            good = listOf(
                "Staying within your own limit keeps this habit in balance",
                "Knowing when it happens makes it easier to cut back",
            ),
            notGood = listOf(
                "Going over your limit often makes it harder to keep under control",
            ),
            source = "Your own goal settings",
        )
        else -> HabitGuidance(
            good = listOf(
                "Doing it regularly builds the habit until it feels automatic",
                "Reaching your goal most days adds up to real progress",
            ),
            notGood = listOf(
                "Skipping several days in a row makes it harder to restart",
            ),
            source = "Your own goal settings",
        )
    }
}
