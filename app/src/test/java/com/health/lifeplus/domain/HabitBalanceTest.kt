package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitBalanceTest {
    private fun item(id: Long, key: String, goal: Double?, type: GoalType) = DashItem(
        id, key, key, key, key, "drinks", Aggregation.SUM, "cups", 1.0,
        goal, null, type, 0.0, null, 0, false, false,
    )

    private val today = LocalDate.of(2026, 12, 12)
    private val from = today.minusDays(6)

    private fun balance(items: List<DashItem>, records: List<DatedRecord>) =
        buildHabitBalance(buildPeriodStats(items, records, StatsPeriod.CUSTOM, from, today), BalanceRange.WEEK)

    @Test
    fun scoreIsTheAverageOfEveryDaysCompletion() {
        // 2 of 3 yesterday, 3 of 3 today, 5 days without a record → (66.7 + 100 + 0 × 5) / 7 = 24 %.
        val water = item(1, "water", 3.0, GoalType.MINIMUM)
        val b = balance(
            listOf(water),
            listOf(DatedRecord(1, today.minusDays(1), 2.0), DatedRecord(1, today, 3.0)),
        )
        val e = b.entries.single()
        assertEquals(0.2381f, e.score!!, 0.001f)
        assertEquals(24, e.percent)
        assertEquals(2, e.loggedDays)
    }

    @Test
    fun doingMoreThanTheGoalNeverCountsExtra() {
        // 6 of 3 (200 %) and 1 of 3 (33 %) → (100 + 33) / 7 = 19 %, not (200 + 33) / 7 = 33 %.
        val water = item(1, "water", 3.0, GoalType.MINIMUM)
        val b = balance(
            listOf(water),
            listOf(DatedRecord(1, today.minusDays(1), 6.0), DatedRecord(1, today, 1.0)),
        )
        assertEquals(19, b.entries.single().percent)
    }

    @Test
    fun aLimitDayCountsAmountOverGoal() {
        // Limit 4 cups: 1/4 yesterday and 1/4 today → (25 + 25) / 7 = 7 %.
        val coffee = item(2, "coffee", 4.0, GoalType.MAXIMUM)
        val b = balance(
            listOf(coffee),
            listOf(DatedRecord(2, today.minusDays(1), 1.0), DatedRecord(2, today, 1.0)),
        )
        assertEquals(0.0714f, b.entries.single().score!!, 0.001f)
        assertEquals(7, b.entries.single().percent)
    }

    @Test
    fun groupsStrongWeakAndUnloggedAndSkipsHabitsWithoutGoals() {
        val water = item(1, "water", 4.0, GoalType.MINIMUM)
        val walk = item(2, "walk", 10.0, GoalType.MINIMUM)
        val sleep = item(3, "sleep", 8.0, GoalType.MINIMUM)
        val notes = item(4, "notes", null, GoalType.NONE)
        val b = balance(
            listOf(water, walk, sleep, notes),
            (0L..6L).map { DatedRecord(1, today.minusDays(it), 4.0) } + listOf(
                DatedRecord(2, today, 2.0),
                DatedRecord(4, today, 1.0),
            ),
        )
        assertEquals(listOf("water", "walk", "sleep"), b.entries.map { it.item.builtInKey })
        assertEquals(listOf("water"), b.strong.map { it.item.builtInKey })
        assertEquals(listOf("walk"), b.weak.map { it.item.builtInKey })
        assertEquals(listOf("sleep"), b.unlogged.map { it.item.builtInKey })
        assertNull(b.entries[2].percent)
    }
}
