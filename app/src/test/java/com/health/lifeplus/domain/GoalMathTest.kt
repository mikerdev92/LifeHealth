package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalMathTest {
    @Test
    fun missingDayIsNotZero() {
        val empty = dayTotal(emptyList(), Aggregation.SUM)
        assertFalse(empty.hasData)
        val zero = dayTotal(listOf(0.0), Aggregation.SUM)
        assertTrue(zero.hasData)
        assertEquals(0.0, zero.total, 0.0)
    }

    @Test
    fun latestUsesTheLastReading() {
        val total = dayTotal(listOf(70.0, 71.5), Aggregation.LATEST)
        assertEquals(71.5, total.total, 0.0)
    }

    @Test
    fun minimumProgressAndMet() {
        val midway = goalSnapshot(DayTotal(true, 4.0), GoalSpec(GoalType.MINIMUM, 8.0))
        assertEquals(0.5, midway.fraction!!, 0.001)
        assertFalse(midway.met!!)
        val met = goalSnapshot(DayTotal(true, 8.0), GoalSpec(GoalType.MINIMUM, 8.0))
        assertTrue(met.met!!)
        val none = goalSnapshot(DayTotal(false, 0.0), GoalSpec(GoalType.MINIMUM, 8.0))
        assertNull(none.fraction)
        assertNull(none.met)
    }

    @Test
    fun maximumShowsAmountUsedAndAbove() {
        // 2 of 4 is 50 %: not yet met (met means 100 %).
        val within = goalSnapshot(DayTotal(true, 2.0), GoalSpec(GoalType.MAXIMUM, 4.0))
        assertEquals(0.5, within.fraction!!, 0.001)
        assertFalse(within.met!!)
        assertFalse(within.aboveGoal)
        val full = goalSnapshot(DayTotal(true, 4.0), GoalSpec(GoalType.MAXIMUM, 4.0))
        assertTrue(full.met!!)
        assertFalse(full.aboveGoal)
        val above = goalSnapshot(DayTotal(true, 5.0), GoalSpec(GoalType.MAXIMUM, 4.0))
        assertEquals(1.25, above.fraction!!, 0.001)
        assertFalse(above.met!!)
        assertTrue(above.aboveGoal)
    }

    @Test
    fun zeroMaximumMeansNoneLogged() {
        val clear = goalSnapshot(DayTotal(true, 0.0), GoalSpec(GoalType.MAXIMUM, 0.0))
        assertTrue(clear.met!!)
        assertFalse(clear.aboveGoal)
        val smoked = goalSnapshot(DayTotal(true, 1.0), GoalSpec(GoalType.MAXIMUM, 0.0))
        assertFalse(smoked.met!!)
        assertTrue(smoked.aboveGoal)
    }

    @Test
    fun rangeIsMetInsideTheBand() {
        val spec = GoalSpec(GoalType.RANGE, goal = 2.0, goalMax = 4.0)
        assertTrue(goalSnapshot(DayTotal(true, 3.0), spec).met!!)
        assertFalse(goalSnapshot(DayTotal(true, 5.0), spec).met!!)
        assertTrue(goalSnapshot(DayTotal(true, 5.0), spec).aboveGoal)
    }

    @Test
    fun stepCannotPushTheTotalOutOfBounds() {
        val empty = DayTotal(false, 0.0)
        assertFalse(canApplyDelta(empty, -1.0, min = 0.0, max = null))
        assertTrue(canApplyDelta(empty, 1.0, min = 0.0, max = null))
        val almostFull = DayTotal(true, 7.5)
        assertFalse(canApplyDelta(almostFull, 1.0, min = 0.0, max = 8.0))
        assertTrue(canApplyDelta(almostFull, -1.0, min = 0.0, max = 8.0))
    }

    @Test
    fun minutesFormat() {
        assertEquals("0 m", formatMinutes(0.0))
        assertEquals("15 m", formatMinutes(15.0))
        assertEquals("1 h", formatMinutes(60.0))
        assertEquals("7 h 20 m", formatMinutes(440.0))
    }
}
