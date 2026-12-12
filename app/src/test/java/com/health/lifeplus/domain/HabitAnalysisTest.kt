package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitAnalysisTest {
    private val today = LocalDate.of(2026, 12, 11) // Friday

    @Test
    fun completionStreaksAndMissingDays() {
        // Last 7 days: goal met on the last 3 days, below goal 2 days before, 2 days unlogged.
        val records = listOf(
            rec(-4, 3.0, 9), rec(-3, 5.0, 9),
            rec(-2, 8.0, 8), rec(-1, 9.0, 8), rec(0, 8.0, 7),
        )
        val a = buildHabitAnalysis(water(), records, AnalysisRange.WEEK, today, Locale.US, TestContent.bundled)
        assertEquals(7, a.daysInRange)
        assertEquals(5, a.loggedDays)
        assertEquals(3, a.metDays)
        assertEquals(2, a.missDays)
        assertEquals(3, a.currentStreak)
        assertEquals(3, a.bestStreak)
        // (3/8 + 5/8 + 100 % × 3 + 0 % × 2) / 7 = 4 / 7.
        assertEquals(4f / 7f, a.completionRate!!, 0.001f)
        assertEquals(6.6, a.average!!, 0.001)
    }

    @Test
    fun completionAveragesEveryDaysAmountOverGoal() {
        // Goal 8: 2 of 8 (25 %) yesterday and today → (25 + 25) / 7 = 7 %.
        val a = buildHabitAnalysis(water(), listOf(rec(-1, 2.0, 9), rec(0, 2.0, 9)), AnalysisRange.WEEK, today, Locale.US, TestContent.bundled)
        assertEquals(0.5f / 7f, a.completionRate!!, 0.001f)
        // Friday (today) occurs once in the week: 25 %.
        assertEquals(0.25f, a.weekdays.first { it.day == java.time.DayOfWeek.FRIDAY }.completion!!, 0.001f)
    }

    @Test
    fun limitDaysAreMetOnlyAtOneHundredPercentAndOverIsSeparate() {
        // Limit 4 cups: 1 (25 %), 2 (50 %), 4 (met), 6 (over the limit).
        val coffee = water().copy(builtInKey = "coffee", goal = 4.0, goalType = GoalType.MAXIMUM)
        val records = listOf(rec(-3, 1.0, 9), rec(-2, 2.0, 9), rec(-1, 4.0, 9), rec(0, 6.0, 9))
        val a = buildHabitAnalysis(coffee, records, AnalysisRange.WEEK, today, Locale.US, TestContent.bundled)
        assertEquals(1, a.metDays)
        assertEquals(1, a.overDays)
        assertEquals(listOf(false, false, true, false), a.days.takeLast(4).map { it.met })
        assertEquals(listOf(false, false, false, true), a.days.takeLast(4).map { it.over })
    }

    @Test
    fun todayNotYetLoggedKeepsStreak() {
        val records = (1..4).map { rec(-it, 8.0, 9) }
        val a = buildHabitAnalysis(water(), records, AnalysisRange.WEEK, today, Locale.US, TestContent.bundled)
        assertEquals(4, a.currentStreak)
    }

    @Test
    fun timeOfDayUsesOnlyTimedRecords() {
        val records = listOf(
            rec(-3, 2.0, 8), rec(-2, 2.0, 8), rec(-1, 2.0, 9), rec(-1, 2.0, 20),
            TimedRecord(today, null, 5.0), // synced: no time
        )
        val a = buildHabitAnalysis(water(), records, AnalysisRange.WEEK, today, Locale.US, TestContent.bundled)
        assertEquals(4, a.timedSamples)
        assertEquals(2, a.hourCounts[8])
        val morning = a.dayparts.first { it.part == Daypart.MORNING }
        assertEquals(0.75f, morning.share, 0.001f)
        assertNotNull(a.timing.yourPattern)
        assertEquals(LocalTime.of(8, 0), a.typicalTime)
    }

    @Test
    fun weekdayPatternFindsStrongAndWeakDays() {
        // 4 weeks: meet the goal every Monday, never on Sunday.
        val records = (0 until 28).mapNotNull { back ->
            val d = today.minusDays(back.toLong())
            when (d.dayOfWeek) {
                DayOfWeek.MONDAY -> TimedRecord(d, LocalTime.of(9, 0), 9.0)
                DayOfWeek.SUNDAY -> TimedRecord(d, LocalTime.of(9, 0), 2.0)
                else -> null
            }
        }
        val a = buildHabitAnalysis(water(), records, AnalysisRange.MONTH, today, Locale.US, TestContent.bundled)
        assertEquals(DayOfWeek.MONDAY, a.bestWeekday?.day)
        assertEquals(DayOfWeek.SUNDAY, a.weakestWeekday?.day)
        assertTrue(a.notes.any { it.title.contains("Monday") })
    }

    @Test
    fun limitHabitTreatsLowerAsImproving() {
        val coffee = water().copy(builtInKey = "coffee", title = "Coffee", goal = 4.0, goalType = GoalType.MAXIMUM)
        val current = (0..6).map { rec(-it, 2.0, 10) }
        val previous = (7..13).map { rec(-it, 5.0, 16) }
        val a = buildHabitAnalysis(coffee, current + previous, AnalysisRange.WEEK, today, Locale.US, TestContent.bundled)
        assertEquals(TrendLabel.IMPROVING, a.trend)
        assertEquals("Within your limit", a.verdictTitle)
        assertTrue(a.timing.window.contains("2 PM"))
    }

    @Test
    fun emptyHistoryIsHonest() {
        val a = buildHabitAnalysis(water(), emptyList(), AnalysisRange.MONTH, today, Locale.US, TestContent.bundled)
        assertNull(a.average)
        assertEquals(0, a.loggedDays)
        assertEquals("No records yet", a.verdictTitle)
        assertEquals(TrendLabel.NOT_ENOUGH_DATA, a.trend)
    }

    private fun rec(dayOffset: Int, value: Double, hour: Int) =
        TimedRecord(today.plusDays(dayOffset.toLong()), LocalTime.of(hour, 0), value)

    private fun water() = DashItem(
        id = 1L,
        builtInKey = "water",
        title = "Water",
        iconKey = "water",
        colorKey = "water",
        category = "drinks",
        aggregation = Aggregation.SUM,
        unitLabel = "cups",
        step = 1.0,
        goal = 8.0,
        goalMax = null,
        goalType = GoalType.MINIMUM,
        min = 0.0,
        max = null,
        decimals = 0,
        duration = false,
        grouped = false,
    )
}
