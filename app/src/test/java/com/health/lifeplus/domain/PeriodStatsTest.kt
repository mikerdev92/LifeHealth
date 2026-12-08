package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodStatsTest {
    @Test
    fun missingDaysStayGapsNotZeros() {
        val item = sampleItem()
        val monday = LocalDate.of(2026, 12, 7)
        val (from, to) = periodBounds(monday, StatsPeriod.WEEK)
        val bundle = buildPeriodStats(
            items = listOf(item),
            records = listOf(
                DatedRecord(item.id, monday, 8.0),
                DatedRecord(item.id, monday.plusDays(2), 6.0),
            ),
            period = StatsPeriod.WEEK,
            from = from,
            to = to,
        )
        val points = bundle.items.single().points
        assertEquals(7, points.size)
        assertTrue(points[0].hasData)
        assertTrue(!points[1].hasData)
        assertEquals(0.0, points[1].total, 0.0)
        assertEquals(7.0, bundle.items.single().average!!, 0.001)
    }

    @Test
    fun maximumGoalImprovesWhenAverageFalls() {
        val item = sampleItem(goalType = GoalType.MAXIMUM, goal = 4.0, key = "coffee")
        val monday = LocalDate.of(2026, 12, 7)
        val (from, to) = periodBounds(monday, StatsPeriod.WEEK)
        val current = (0..4).map { DatedRecord(item.id, monday.plusDays(it.toLong()), 2.0) }
        val previous = (-7..-3).map { DatedRecord(item.id, monday.plusDays(it.toLong()), 5.0) }
        val bundle = buildPeriodStats(
            items = listOf(item),
            records = previous + current,
            period = StatsPeriod.WEEK,
            from = from,
            to = to,
        )
        assertEquals(TrendLabel.IMPROVING, bundle.items.single().trendLabel)
    }

    @Test
    fun dayPeriodHasSinglePoint() {
        val item = sampleItem()
        val day = LocalDate.of(2026, 12, 8)
        val (from, to) = periodBounds(day, StatsPeriod.DAY)
        val bundle = buildPeriodStats(
            items = listOf(item),
            records = listOf(DatedRecord(item.id, day, 5.0)),
            period = StatsPeriod.DAY,
            from = from,
            to = to,
        )
        assertEquals(1, bundle.items.single().points.size)
        assertEquals(5.0, bundle.items.single().average!!, 0.0)
    }

    @Test
    fun bucketDayPointsGroupsByWeekAndMonth() {
        val monday = LocalDate.of(2026, 11, 30) // Monday
        val days = (0..13).map { offset ->
            DayPoint(
                date = monday.plusDays(offset.toLong()),
                hasData = true,
                total = 2.0 + offset,
                met = true,
            )
        }
        val weeks = bucketDayPoints(days, StatsPeriod.WEEK)
        assertEquals(2, weeks.size)
        assertEquals(monday, weeks[0].date)
        assertEquals(monday.plusDays(7), weeks[1].date)
        val months = bucketDayPoints(days, StatsPeriod.MONTH)
        assertEquals(2, months.size)
        assertEquals(LocalDate.of(2026, 11, 1), months[0].date)
        assertEquals(LocalDate.of(2026, 12, 1), months[1].date)
    }

    @Test
    fun customPeriodUsesProvidedBounds() {
        val item = sampleItem()
        val from = LocalDate.of(2026, 12, 1)
        val to = LocalDate.of(2026, 12, 3)
        val (resolvedFrom, resolvedTo) = periodBounds(
            anchor = to,
            period = StatsPeriod.CUSTOM,
            customFrom = from,
            customTo = to,
        )
        assertEquals(from, resolvedFrom)
        assertEquals(to, resolvedTo)
        val bundle = buildPeriodStats(
            items = listOf(item),
            records = listOf(
                DatedRecord(item.id, from, 2.0),
                DatedRecord(item.id, to, 4.0),
            ),
            period = StatsPeriod.CUSTOM,
            from = resolvedFrom,
            to = resolvedTo,
        )
        assertEquals(3, bundle.items.single().points.size)
        assertEquals(3.0, bundle.items.single().average!!, 0.0)
    }

    private fun sampleItem(
        goalType: GoalType = GoalType.MINIMUM,
        goal: Double? = 8.0,
        key: String = "water",
    ) = DashItem(
        id = 1L,
        builtInKey = key,
        title = key.replaceFirstChar { it.titlecase() },
        iconKey = key,
        colorKey = key,
        category = "drinks",
        aggregation = Aggregation.SUM,
        unitLabel = "cups",
        step = 1.0,
        goal = goal,
        goalMax = null,
        goalType = goalType,
        min = 0.0,
        max = null,
        decimals = 0,
        duration = false,
        grouped = false,
    )
}
