package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentTodayTest {
    private val locale = Locale.US
    private val day = LocalDate.of(2026, 12, 8)

    @Test
    fun enabledCatalogMatchesTheTodayList() {
        val enabled = defaultCatalog().filter { it.enabled }
        assertEquals(
            listOf(
                "water",
                "coffee",
                "cigarettes",
                "steps",
                "sleep",
                "reading",
                "calls",
                "call_minutes",
                "messages",
                "screen",
            ),
            enabled.map { it.builtInKey },
        )
        assertEquals(8.0, enabled.first { it.builtInKey == "water" }.goal!!, 0.0)
        assertEquals(GoalType.MAXIMUM, enabled.first { it.builtInKey == "coffee" }.goalType)
        assertEquals(1000.0, enabled.first { it.builtInKey == "steps" }.step, 0.0)
        assertEquals(480.0, enabled.first { it.builtInKey == "sleep" }.goal!!, 0.0)
        assertEquals("Call time", enabled.first { it.builtInKey == "call_minutes" }.title)
        assertEquals(defaultCatalog().size, defaultCatalog().map { it.builtInKey }.toSet().size)
    }

    @Test
    fun autoTrackedPhoneMetricsCannotBeSteppedManually() {
        val presented = presentToday(snapshot(records = emptyList()), locale).items
        val auto = presented.filter { it.builtInKey in AutoTrackedBuiltIns }
        assertEquals(
            setOf("calls", "call_minutes", "messages", "screen"),
            auto.map { it.builtInKey }.toSet(),
        )
        auto.forEach { item ->
            assertTrue(item.autoTracked)
            assertFalse(item.canIncrease)
            assertFalse(item.canDecrease)
        }
        // Steps can still be logged by hand; sensor sync adds its own record.
        val steps = presented.first { it.builtInKey == "steps" }
        assertFalse(steps.autoTracked)
        assertTrue(steps.canIncrease)
        val water = presented.first { it.builtInKey == "water" }
        assertFalse(water.autoTracked)
        assertTrue(water.canIncrease)
    }

    @Test
    fun emptyItemsStayNoDataAndStillAcceptAStep() {
        val water = presentToday(snapshot(records = emptyList()), locale).items.first { it.builtInKey == "water" }
        assertFalse(water.hasData)
        assertNull(water.valueText)
        assertNull(water.percent)
        assertFalse(water.canDecrease)
        assertTrue(water.canIncrease)
        assertEquals("1 cup", water.stepText)
    }

    @Test
    fun storedZeroIsRealData() {
        val water = presentToday(
            snapshot(records = listOf(record(1, 1, 0.0))),
            locale,
        ).items.first()
        assertTrue(water.hasData)
        assertEquals("0 / 8 cups", water.valueText)
    }

    @Test
    fun photoNumbersLandOnTheRowsAndRings() {
        val presented = presentToday(
            snapshot(
                records = listOf(
                    record(1, 1, 4.0),
                    record(2, 2, 2.0),
                    record(3, 3, 3.0),
                    record(4, 4, 3860.0),
                    record(5, 5, 440.0),
                    record(6, 6, 20.0),
                ),
            ),
            locale,
        )
        val byKey = presented.items.associateBy { it.builtInKey }
        assertEquals("4 / 8 cups", byKey.getValue("water").valueText)
        assertEquals(50, byKey.getValue("water").percent)
        assertEquals("2 / 4 cups", byKey.getValue("coffee").valueText)
        assertEquals(50, byKey.getValue("coffee").percent)
        assertFalse(byKey.getValue("coffee").aboveGoal)
        assertEquals("3 / 0", byKey.getValue("cigarettes").valueText)
        assertEquals("3,860 / 8,000", byKey.getValue("steps").valueText)
        assertEquals(48, byKey.getValue("steps").percent)
        assertEquals("7 h 20 m / 8 h", byKey.getValue("sleep").valueText)
        assertEquals(92, byKey.getValue("sleep").percent)
        assertEquals("20 / 30 min", byKey.getValue("reading").valueText)
        assertEquals("3,860", presented.steps!!.primaryText)
        assertEquals("8,000", presented.steps.goalText)
        assertEquals("7 h 20 m", presented.sleep!!.primaryText)
        assertEquals("8 h", presented.sleep.goalText)
        assertFalse(presented.sleep.met!!)
    }

    @Test
    fun coffeeAboveTheMaximumIsFlagged() {
        val coffee = presentToday(
            snapshot(records = listOf(record(1, 2, 5.0))),
            locale,
        ).coffee!!
        assertTrue(coffee.aboveGoal)
        assertEquals(false, coffee.met)
        assertEquals(125, coffee.percent)
        assertEquals(1f, coffee.barFraction)
    }

    @Test
    fun sleepMeetsTheGoalAtEightHours() {
        val sleep = presentToday(
            snapshot(records = listOf(record(1, 5, 480.0))),
            locale,
        ).sleep!!
        assertTrue(sleep.met!!)
        assertEquals("8 h", sleep.primaryText)
    }

    @Test
    fun timelineRunsNewestFirstWithARunningTotal() {
        val timeline = presentToday(
            snapshot(
                records = listOf(
                    record(id = 10, itemId = 1, value = 1.0, time = LocalTime.of(7, 20)),
                    record(id = 11, itemId = 1, value = 1.0, time = LocalTime.of(10, 24)),
                ),
            ),
            locale,
        ).timeline
        assertEquals(2, timeline.size)
        assertEquals(11L, timeline[0].id)
        assertTrue(timeline[0].timeText.startsWith("10:24"))
        assertTrue(timeline[0].timeText.contains("AM"))
        assertEquals("+1 cup water", timeline[0].headline)
        assertEquals("2 / 8 cups", timeline[0].detail)
        assertEquals("+1 cup water", timeline[1].headline)
        assertEquals("1 / 8 cups", timeline[1].detail)
    }

    @Test
    fun stepHeadlineUsesGrouping() {
        val headline = presentToday(
            snapshot(records = listOf(record(1, 4, 1860.0, LocalTime.of(7, 50)))),
            locale,
        ).timeline.single().headline
        assertEquals("+1,860 steps", headline)
    }

    @Test
    fun noteStampUsesTheSavedZone() {
        val presented = presentToday(
            snapshot(records = emptyList()).copy(
                note = DashNote(
                    text = "Feeling good today",
                    updatedAt = Instant.parse("2026-12-08T01:22:00Z"),
                    zone = ZoneOffset.UTC,
                ),
            ),
            locale,
        )
        assertEquals("Feeling good today", presented.noteText)
        val stamp = presented.noteStamp.orEmpty()
        assertTrue(stamp.startsWith("Dec 8, 1:22"))
        assertTrue(stamp.contains("AM"))
    }

    private fun snapshot(records: List<DashRecord>) = DashboardSnapshot(
        date = day,
        items = catalogItems(),
        records = records,
        note = null,
    )

    private fun record(
        id: Long,
        itemId: Long,
        value: Double,
        time: LocalTime = LocalTime.of(9, 0),
    ) = DashRecord(id = id, itemId = itemId, time = time, value = value)

    private fun catalogItems(): List<DashItem> {
        return defaultCatalog().filter { it.enabled }.mapIndexed { index, item ->
            DashItem(
                id = (index + 1).toLong(),
                builtInKey = item.builtInKey,
                title = item.title,
                iconKey = item.iconKey,
                colorKey = item.colorKey,
                category = item.category,
                aggregation = item.aggregation,
                unitLabel = item.unitLabel,
                step = item.step,
                goal = item.goal,
                goalMax = null,
                goalType = item.goalType,
                min = item.min,
                max = item.max,
                decimals = item.decimals,
                duration = item.type == com.health.lifeplus.domain.model.ItemType.DURATION,
                grouped = item.grouped,
            )
        }
    }
}
