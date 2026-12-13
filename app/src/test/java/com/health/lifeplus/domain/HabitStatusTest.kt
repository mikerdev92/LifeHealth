package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitStatusTest {
    private val today = LocalDate.of(2026, 12, 14)

    private fun report(items: List<DashItem>, records: List<DatedRecord>, now: LocalTime = LocalTime.of(18, 0)) =
        buildInsightsReport(
            buildPeriodStats(items, records, StatsPeriod.CUSTOM, today.minusDays(6), today),
            now,
            TestContent.bundled,
            Locale.US,
        )

    @Test
    fun statesFollowGoalTypes() {
        val water = item(1, "water", GoalType.MINIMUM, 9.0)
        val coffee = item(2, "coffee", GoalType.MAXIMUM, 4.0)
        val cigs = item(3, "cigarettes", GoalType.MAXIMUM, 0.0)
        val steps = item(4, "steps", GoalType.MINIMUM, 9000.0)
        val r = report(
            listOf(water, coffee, cigs, steps),
            listOf(
                DatedRecord(1, today, 2.0),
                DatedRecord(2, today, 3.0),
                DatedRecord(3, today, 2.0),
            ),
        )
        val byId = r.states.associateBy { it.itemId }
        assertEquals(HabitState.IN_PROGRESS, byId.getValue(1).state)
        assertEquals(HabitState.WITHIN_LIMIT, byId.getValue(2).state)
        assertEquals(HabitState.OVER, byId.getValue(3).state)
        assertEquals(HabitState.NOT_STARTED, byId.getValue(4).state)
        assertEquals(TodayCounts(done = 1, inProgress = 1, notStarted = 1, over = 1), r.counts)
    }

    @Test
    fun overLimitComesFirstThenBehindPace() {
        val water = item(1, "water", GoalType.MINIMUM, 9.0)
        val cigs = item(3, "cigarettes", GoalType.MAXIMUM, 0.0)
        val r = report(listOf(water, cigs), listOf(DatedRecord(1, today, 2.0), DatedRecord(3, today, 2.0)))
        assertEquals(3L, r.actions.first().itemId)
        assertEquals(1L, r.actions[1].itemId)
        // 18:00 is well into the day and 2 of 9 is behind pace.
        assertTrue(r.actions[1].body.contains("behind pace"))
        assertTrue(r.tooMuch.any { it.itemId == 3L })
        assertTrue(r.actions.all { it.title.isNotBlank() && !it.title.contains("{") })
    }

    @Test
    fun nothingLoggedLatelyIsFlaggedButEmptyLimitIsNotATask() {
        val steps = item(4, "steps", GoalType.MINIMUM, 9000.0)
        val cigs = item(3, "cigarettes", GoalType.MAXIMUM, 0.0)
        val r = report(listOf(steps, cigs), emptyList())
        assertTrue(r.lately.any { it.itemId == 4L })
        assertTrue(r.actions.none { it.itemId == 3L })
        assertEquals(1, r.counts.notStarted)
    }

    @Test
    fun widgetTipShowsAmountsOnlyWhenUnlocked() {
        val water = item(1, "water", GoalType.MINIMUM, 9.0)
        val cigs = item(3, "cigarettes", GoalType.MAXIMUM, 0.0)
        val r = report(listOf(water, cigs), listOf(DatedRecord(1, today, 2.0), DatedRecord(3, today, 2.0)))
        val open = buildTodayTip(r, private = false, content = TestContent.bundled)
        val locked = buildTodayTip(r, private = true, content = TestContent.bundled)
        assertTrue(open, open.startsWith("Stop Cigarettes") && open.contains("Water: 7 cups to go"))
        assertTrue(locked, locked.contains("Cigarettes") && locked.contains("Water"))
        assertTrue(locked, locked.none { it.isDigit() })
        assertTrue(!open.contains("{") && !locked.contains("{"))
    }

    @Test
    fun widgetTipAllClearWhenGoalsMet() {
        val water = item(1, "water", GoalType.MINIMUM, 2.0)
        val r = report(listOf(water), listOf(DatedRecord(1, today, 2.0)))
        assertEquals(TestContent.raw.getValue("insights.tip.allClear"), buildTodayTip(r, true, TestContent.bundled))
    }

    @Test
    fun everyInsightsKeyHasChinese() {
        val missing = TestContent.raw.keys
            .filter { it.startsWith("insights.") && !it.startsWith("insights.thresholds.") }
            .filter { TestContent.raw.getValue(it).toDoubleOrNull() == null }
            .filter { it !in TestContent.rows("zh") }
        assertEquals(emptyList<String>(), missing)
    }

    private fun item(id: Long, key: String, type: GoalType, goal: Double) = DashItem(
        id = id,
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
        goalType = type,
        min = 0.0,
        max = null,
        decimals = 0,
        duration = false,
        grouped = false,
    )
}
