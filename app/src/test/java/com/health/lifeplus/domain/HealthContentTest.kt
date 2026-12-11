package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthContentTest {
    private val content = TestContent.bundled

    @Test
    fun placeholdersAreFilled() {
        val body = content.text("insights.habits.water.streak.body", mapOf("streak" to 5))
        assertEquals("You met your water goal for 5 days in a row ending this period.", body)
    }

    @Test
    fun userOverrideWinsKeyByKey() {
        val edited = HealthContent(
            HealthContent.merge(
                TestContent.raw,
                mapOf("insights" to mapOf("habits" to mapOf("coffee" to mapOf("overGoal" to mapOf("title" to "Too much coffee!"))))),
            ),
        )
        assertEquals("Too much coffee!", edited.text("insights.habits.coffee.overGoal.title"))
        // Untouched sibling keys keep the bundled text.
        assertTrue(edited.text("insights.habits.coffee.overGoal.body").startsWith("This period is above"))
    }

    @Test
    fun editedReferenceChangesTargets() {
        val metrics = ProfileMetrics("male", LocalDate.of(1995, 5, 1), 180.0, 80.0, LocalDate.of(2026, 5, 1))
        val edited = HealthContent(
            HealthContent.merge(
                TestContent.raw,
                mapOf("healthReference" to mapOf("coffee" to mapOf("adultCups" to 3), "water" to mapOf("mlPerKg" to mapOf("male" to 30)))),
            ),
        )
        assertEquals(4.0, calculateDailyTargets(metrics, content).coffeeCups, 0.0)
        assertEquals(3.0, calculateDailyTargets(metrics, edited).coffeeCups, 0.0)
        assertEquals(10.0, calculateDailyTargets(metrics, edited).waterCups, 0.0) // 80 kg × 30 ml / 240
    }

    @Test
    fun aliasAndFallbackSectionsResolve() {
        assertEquals("habitPage.habits.calls", content.habitSection("messages", limitGoal = true))
        assertEquals("habitPage.habits._maximum", content.habitSection(null, limitGoal = true))
        assertEquals("habitPage.habits._minimum", content.habitSection("custom_thing", limitGoal = false))
    }

    @Test
    fun everyBuiltInHabitHasFullAdvice() {
        listOf("water", "coffee", "cigarettes", "steps", "sleep", "reading", "screen", "calls", "call_minutes", "messages")
            .forEach { key ->
                val section = content.habitSection(key, limitGoal = false)
                assertTrue(key, content.text("$section.timing.window").isNotBlank())
                assertTrue(key, content.texts("$section.good").isNotEmpty())
                assertTrue(key, content.texts("$section.notGood").isNotEmpty())
                assertTrue(key, content.text("$section.source").isNotBlank())
            }
    }

    @Test
    fun insightsTextComesFromContent() {
        val coffee = DashItem(
            1L, "coffee", "Coffee", "coffee", "coffee", "drinks", Aggregation.SUM, "cups", 1.0,
            4.0, null, GoalType.MAXIMUM, 0.0, null, 0, false, false,
        )
        val monday = LocalDate.of(2026, 12, 7)
        val (from, to) = periodBounds(monday, StatsPeriod.WEEK)
        val bundle = buildPeriodStats(
            listOf(coffee),
            (0..4).map { DatedRecord(1L, monday.plusDays(it.toLong()), 6.0) },
            StatsPeriod.WEEK, from, to,
        )
        val edited = HealthContent(
            HealthContent.merge(
                TestContent.raw,
                mapOf("insights" to mapOf("habits" to mapOf("coffee" to mapOf("overGoal" to mapOf("title" to "Edited title"))))),
            ),
        )
        assertTrue(buildInsights(bundle, content).any { it.title == "Coffee above your goal" })
        assertTrue(buildInsights(bundle, edited).any { it.title == "Edited title" })
    }

    @Test
    fun habitPageAdviceComesFromContent() {
        val coffee = DashItem(
            1L, "coffee", "Coffee", "coffee", "coffee", "drinks", Aggregation.SUM, "cups", 1.0,
            4.0, null, GoalType.MAXIMUM, 0.0, null, 0, false, false,
        )
        val today = LocalDate.of(2026, 12, 11)
        val edited = HealthContent(
            HealthContent.merge(
                TestContent.raw,
                mapOf("habitPage" to mapOf("habits" to mapOf("coffee" to mapOf("good" to listOf("Edited benefit"))))),
            ),
        )
        val records = listOf(TimedRecord(today, LocalTime.of(9, 0), 2.0))
        val a = buildHabitAnalysis(coffee, records, AnalysisRange.WEEK, today, Locale.US, edited)
        assertEquals(listOf("Edited benefit"), a.guidance.good)
        assertTrue(a.timing.window.contains("2 PM"))
    }
}

