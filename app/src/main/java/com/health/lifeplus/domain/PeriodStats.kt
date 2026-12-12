package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class StatsPeriod {
    DAY,
    WEEK,
    MONTH,
    CUSTOM,
}

enum class StatsChartType {
    BAR,
    LINE,
}

data class DayPoint(
    val date: LocalDate,
    val hasData: Boolean,
    val total: Double,
    val met: Boolean?,
    /** Share of the day's goal achieved (0..1, capped); null without a record or goal. */
    val completion: Double? = null,
    /** Past a limit (MAXIMUM) or above a range. */
    val over: Boolean = false,
)

data class ItemPeriodStats(
    val item: DashItem,
    val points: List<DayPoint>,
    val average: Double?,
    val minimum: Double?,
    val maximum: Double?,
    val daysWithData: Int,
    val goalMetDays: Int,
    val goalMissDays: Int,
    val streak: Int,
    val previousAverage: Double?,
    val trendLabel: TrendLabel,
    val trendReason: TrendReason,
)

/** Why a trend label was chosen; the sentence for each lives in the text database (insights.trendReason). */
enum class TrendReason(val key: String) {
    NO_RECORDS("noRecords"),
    NOT_ENOUGH_DAYS("notEnoughDays"),
    NO_PREVIOUS("noPrevious"),
    NEAR_ZERO_BOTH("nearZeroBoth"),
    MOVED_UP("movedUp"),
    MOVED_DOWN("movedDown"),
    WITHIN_STABLE("withinStable"),
    ROSE("rose"),
    FELL("fell"),
}

enum class TrendLabel {
    IMPROVING,
    DECLINING,
    STABLE,
    HIGHER,
    LOWER,
    NOT_ENOUGH_DATA,
}

data class PeriodBundle(
    val period: StatsPeriod,
    val from: LocalDate,
    val to: LocalDate,
    val items: List<ItemPeriodStats>,
)

fun periodBounds(
    anchor: LocalDate,
    period: StatsPeriod,
    customFrom: LocalDate? = null,
    customTo: LocalDate? = null,
): Pair<LocalDate, LocalDate> = when (period) {
    StatsPeriod.DAY -> anchor to anchor
    StatsPeriod.WEEK -> {
        val from = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
        from to from.plusDays(6)
    }
    StatsPeriod.MONTH -> {
        val from = anchor.withDayOfMonth(1)
        from to from.plusMonths(1).minusDays(1)
    }
    StatsPeriod.CUSTOM -> {
        val rawFrom = customFrom ?: anchor.minusDays(6)
        val rawTo = customTo ?: anchor
        if (rawFrom.isAfter(rawTo)) rawTo to rawFrom else rawFrom to rawTo
    }
}

fun shiftAnchor(anchor: LocalDate, period: StatsPeriod, direction: Int): LocalDate = when (period) {
    StatsPeriod.DAY -> anchor.plusDays(direction.toLong())
    StatsPeriod.WEEK -> anchor.plusWeeks(direction.toLong())
    StatsPeriod.MONTH -> anchor.plusMonths(direction.toLong())
    StatsPeriod.CUSTOM -> anchor
}

fun previousBounds(from: LocalDate, to: LocalDate): Pair<LocalDate, LocalDate> {
    val length = ChronoUnit.DAYS.between(from, to)
    val prevTo = from.minusDays(1)
    val prevFrom = prevTo.minusDays(length)
    return prevFrom to prevTo
}

fun buildPeriodStats(
    items: List<DashItem>,
    records: List<DatedRecord>,
    period: StatsPeriod,
    from: LocalDate,
    to: LocalDate,
): PeriodBundle {
    val (prevFrom, prevTo) = previousBounds(from, to)
    val days = generateSequence(from) { d -> d.plusDays(1).takeIf { !it.isAfter(to) } }.toList()
    val prevDays = generateSequence(prevFrom) { d -> d.plusDays(1).takeIf { !it.isAfter(prevTo) } }.toList()
    // One pass: item → day → values (keeps record order, so LATEST stays correct).
    // Long periods used to rescan every record for every day.
    val byItemDay = records.groupBy { it.itemId }
        .mapValues { (_, list) -> list.groupBy({ it.date }, { it.value }) }
    val stats = items.map { item ->
        val itemDays = byItemDay[item.id].orEmpty()
        val points = days.map { day ->
            val dayValues = itemDays[day].orEmpty()
            val total = dayTotal(dayValues, item.aggregation)
            val spec = GoalSpec(item.goalType, item.goal, item.goalMax)
            val goal = goalSnapshot(total, spec)
            DayPoint(
                date = day,
                hasData = total.hasData,
                total = total.total,
                met = goal.met,
                completion = dayCompletion(total, spec),
                over = goal.aboveGoal,
            )
        }
        val prevPoints = prevDays.map { day ->
            dayTotal(itemDays[day].orEmpty(), item.aggregation)
        }
        val dataPoints = points.filter { it.hasData }
        val prevData = prevPoints.filter { it.hasData }
        val average = dataPoints.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
        val previousAverage = prevData.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
        val trend = trendLabel(
            currentAvg = average,
            previousAvg = previousAverage,
            goalType = item.goalType,
            daysWithData = dataPoints.size,
            multiDay = days.size > 1,
        )
        ItemPeriodStats(
            item = item,
            points = points,
            average = average,
            minimum = dataPoints.minOfOrNull { it.total },
            maximum = dataPoints.maxOfOrNull { it.total },
            daysWithData = dataPoints.size,
            goalMetDays = dataPoints.count { it.met == true },
            goalMissDays = dataPoints.count { it.met == false },
            streak = streakFrom(points, item.goalType),
            previousAverage = previousAverage,
            trendLabel = trend.first,
            trendReason = trend.second,
        )
    }
    return PeriodBundle(period = period, from = from, to = to, items = stats)
}

data class DatedRecord(
    val itemId: Long,
    val date: LocalDate,
    val value: Double,
)

private fun streakFrom(points: List<DayPoint>, goalType: GoalType): Int {
    var streak = 0
    for (point in points.asReversed()) {
        val counts = when {
            !point.hasData -> false
            goalType == GoalType.NONE -> true
            point.met == true -> true
            else -> false
        }
        if (!counts) break
        streak += 1
    }
    return streak
}

private fun trendLabel(
    currentAvg: Double?,
    previousAvg: Double?,
    goalType: GoalType,
    daysWithData: Int,
    multiDay: Boolean,
): Pair<TrendLabel, TrendReason> {
    if (currentAvg == null) {
        return TrendLabel.NOT_ENOUGH_DATA to TrendReason.NO_RECORDS
    }
    if (multiDay && daysWithData < 3) {
        return TrendLabel.NOT_ENOUGH_DATA to TrendReason.NOT_ENOUGH_DAYS
    }
    if (previousAvg == null) {
        return TrendLabel.NOT_ENOUGH_DATA to TrendReason.NO_PREVIOUS
    }
    val c = currentAvg
    val p = previousAvg
    if (abs(p) <= GOAL_EPSILON) {
        return if (abs(c) <= GOAL_EPSILON) {
            TrendLabel.STABLE to TrendReason.NEAR_ZERO_BOTH
        } else if (c > p) {
            labelForRise(goalType) to TrendReason.MOVED_UP
        } else {
            labelForFall(goalType) to TrendReason.MOVED_DOWN
        }
    }
    val change = (c - p) / abs(p)
    if (abs(change) <= 0.10) {
        return TrendLabel.STABLE to TrendReason.WITHIN_STABLE
    }
    return if (c > p) {
        labelForRise(goalType) to TrendReason.ROSE
    } else {
        labelForFall(goalType) to TrendReason.FELL
    }
}

private fun labelForRise(goalType: GoalType): TrendLabel = when (goalType) {
    GoalType.MINIMUM -> TrendLabel.IMPROVING
    GoalType.MAXIMUM -> TrendLabel.DECLINING
    else -> TrendLabel.HIGHER
}

private fun labelForFall(goalType: GoalType): TrendLabel = when (goalType) {
    GoalType.MINIMUM -> TrendLabel.DECLINING
    GoalType.MAXIMUM -> TrendLabel.IMPROVING
    else -> TrendLabel.LOWER
}

fun goalRatioPoints(items: List<ItemPeriodStats>): List<Pair<DashItem, Float>> =
    items.mapNotNull { stats ->
        val goal = stats.item.goal ?: return@mapNotNull null
        if (stats.item.goalType == GoalType.NONE || goal <= GOAL_EPSILON) return@mapNotNull null
        val avg = stats.average ?: return@mapNotNull null
        val ratio = (avg / goal).toFloat().coerceIn(0f, 1.5f)
        stats.item to ratio
    }

fun trendPercent(current: Double?, previous: Double?): Int? {
    if (current == null || previous == null) return null
    if (abs(previous) <= GOAL_EPSILON) return null
    return (((current - previous) / abs(previous)) * 100.0).toInt()
}

/**
 * Groups daily points into day / week / month buckets for Stats charts.
 * Week buckets start on Monday. Bucket value is the average of days with data.
 */
fun bucketDayPoints(
    points: List<DayPoint>,
    frequency: StatsPeriod,
): List<DayPoint> {
    if (points.isEmpty()) return emptyList()
    if (frequency == StatsPeriod.DAY || frequency == StatsPeriod.CUSTOM) return points
    val groups = linkedMapOf<LocalDate, MutableList<DayPoint>>()
    for (point in points) {
        val key = when (frequency) {
            StatsPeriod.WEEK -> point.date.minusDays((point.date.dayOfWeek.value - 1).toLong())
            StatsPeriod.MONTH -> point.date.withDayOfMonth(1)
            else -> point.date
        }
        groups.getOrPut(key) { mutableListOf() }.add(point)
    }
    return groups.map { (start, days) ->
        val withData = days.filter { it.hasData }
        val average = withData.takeIf { it.isNotEmpty() }?.map { it.total }?.average()
        DayPoint(
            date = start,
            hasData = average != null,
            total = average ?: 0.0,
            met = when {
                withData.isEmpty() -> null
                withData.all { it.met == true } -> true
                withData.any { it.met == false } -> false
                else -> null
            },
            completion = averageCompletion(withData),
        )
    }
}
