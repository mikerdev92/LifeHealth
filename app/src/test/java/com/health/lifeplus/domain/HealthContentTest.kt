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
    fun editedRowChangesOnlyThatText() {
        val edited = HealthContent.fromFlat(TestContent.raw + ("insights.habits.coffee.overGoal.title" to "Too much coffee!"))
        assertEquals("Too much coffee!", edited.text("insights.habits.coffee.overGoal.title"))
        // Untouched sibling keys keep the bundled text.
        assertTrue(edited.text("insights.habits.coffee.overGoal.body").startsWith("This period is above"))
    }

    @Test
    fun editedReferenceChangesTargets() {
        val metrics = ProfileMetrics("male", LocalDate.of(1995, 5, 1), 180.0, 80.0, LocalDate.of(2026, 5, 1))
        val edited = HealthContent.fromFlat(
            TestContent.raw + mapOf("healthReference.coffee.adultCups" to "3", "healthReference.water.mlPerKg.male" to "30"),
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
        val edited = HealthContent.fromFlat(TestContent.raw + ("insights.habits.coffee.overGoal.title" to "Edited title"))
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
        // A list with one row left: good.0 edited, good.1 / good.2 deleted.
        val edited = HealthContent.fromFlat(
            TestContent.raw.filterKeys { !it.startsWith("habitPage.habits.coffee.good.") } +
                ("habitPage.habits.coffee.good.0" to "Edited benefit"),
        )
        val records = listOf(TimedRecord(today, LocalTime.of(9, 0), 2.0))
        val a = buildHabitAnalysis(coffee, records, AnalysisRange.WEEK, today, Locale.US, edited)
        assertEquals(listOf("Edited benefit"), a.guidance.good)
        assertTrue(a.timing.window.contains("2 PM"))
    }

    @Test
    fun chineseRowsReplaceEnglishAndKeepPlaceholders() {
        val zh = HealthContent.fromFlat(TestContent.chinese)
        assertEquals("咖啡超出目标", zh.text("insights.habits.coffee.overGoal.title"))
        assertEquals("你已连续 5 天达到步数目标。", zh.text("insights.habits.steps.streak.body", mapOf("streak" to 5)))
        // Numbers have no Chinese row and fall back to English.
        assertEquals(4, zh.int("healthReference.coffee.adultCups", -1))
        assertEquals(3, zh.texts("habitPage.habits.sleep.good").size)
    }

    @Test
    fun everyPathUsesTheStringNamedAfterIt() {
        healthContentStrings.forEach { (path, id) ->
            val name = path.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").replace('.', '_').replace(Regex("_+"), "_").lowercase()
            assertEquals(name, TestContent.resourceNames[id])
        }
    }

    @Test
    fun everyStringHasChineseWithTheSamePlaceholders() {
        val en = TestContent.strings("values").filterValues { it.getAttribute("translatable") != "false" }
        val zh = TestContent.strings("values-zh")
        assertEquals(en.keys, zh.keys)
        val argument = Regex("%\\d+\\$[a-z]|%[ds]|\\{\\w+\\}")
        en.forEach { (name, element) ->
            fun arguments(value: String) = argument.findAll(value).map { it.value }.toSet()
            assertEquals(name, arguments(element.text()), arguments(zh.getValue(name).text()))
        }
    }

    /** For plurals the last, "other" form: the only one Chinese has. */
    private fun org.w3c.dom.Element.text(): String {
        val items = getElementsByTagName("item")
        return if (items.length == 0) textContent else items.item(items.length - 1).textContent
    }
}
