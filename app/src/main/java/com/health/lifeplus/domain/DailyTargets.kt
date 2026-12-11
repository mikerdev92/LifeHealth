package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.GoalType
import java.time.LocalDate
import java.time.Period
import kotlin.math.roundToInt

/**
 * Personalized daily targets from Daily_Health_Targets_Reference.docx.
 *
 * Water uses weight (ml ≈ kg × 33). Coffee uses the adult caffeine ceiling.
 * Cigarettes stay at 0. Steps and sleep use age bands.
 */
data class PersonalizedDailyTargets(
    val waterCups: Double,
    val coffeeCups: Double,
    val cigarettes: Double,
    val steps: Double,
    val sleepMinutes: Double,
    val readingMinutes: Double,
)

data class ProfileMetrics(
    val gender: String?,
    val birthDate: LocalDate?,
    val heightCm: Double?,
    val weightKg: Double?,
    val asOf: LocalDate = LocalDate.now(),
) {
    val ageYears: Int?
        get() = birthDate?.let { Period.between(it, asOf).years.coerceAtLeast(0) }
}

/**
 * Numbers come from the `healthReference.*` rows of the text database (from the reference document),
 * so editing that file changes every recommended target. The fallbacks below only apply if
 * a key is missing from the file.
 */
fun calculateDailyTargets(metrics: ProfileMetrics, content: HealthContent): PersonalizedDailyTargets {
    val age = metrics.ageYears
    val weight = metrics.weightKg?.takeIf { it > 0.0 }
    val gender = metrics.gender?.lowercase()?.takeIf { it == "male" || it == "female" } ?: "default"
    val ref = "healthReference"

    val waterMl = when {
        weight != null -> weight * content.number("$ref.water.mlPerKg.$gender", 33.0)
        else -> content.number("$ref.water.fallbackMl.$gender", 2_500.0)
    }.coerceIn(content.number("$ref.water.minMl", 1_600.0), content.number("$ref.water.maxMl", 3_500.0))
    val waterCups = (waterMl / content.number("$ref.water.mlPerCup", 240.0)).roundToInt()
        .coerceIn(content.int("$ref.water.minCups", 7), content.int("$ref.water.maxCups", 15))
        .toDouble()

    return PersonalizedDailyTargets(
        waterCups = waterCups,
        coffeeCups = coffeeCupLimit(age, weight, content).toDouble(),
        cigarettes = content.number("$ref.cigarettes.target", 0.0),
        steps = ageBand(content, "$ref.steps", age, content.number("$ref.steps.default", 8_000.0)),
        sleepMinutes = ageBand(content, "$ref.sleep", age, content.number("$ref.sleep.defaultHours", 8.0)) * 60.0,
        readingMinutes = content.number("$ref.reading.minutes", 30.0),
    )
}

fun CatalogItem.withPersonalizedGoal(targets: PersonalizedDailyTargets): CatalogItem {
    val (goal, goalType) = when (builtInKey) {
        "water" -> targets.waterCups to GoalType.MINIMUM
        "coffee" -> targets.coffeeCups to GoalType.MAXIMUM
        "cigarettes" -> targets.cigarettes to GoalType.MAXIMUM
        "steps" -> targets.steps to GoalType.MINIMUM
        "sleep" -> targets.sleepMinutes to GoalType.MINIMUM
        "reading" -> targets.readingMinutes to GoalType.MINIMUM
        else -> return this
    }
    return copy(goal = goal, goalType = goalType, enabled = true)
}

private fun coffeeCupLimit(age: Int?, weightKg: Double?, content: HealthContent): Int {
    val ref = "healthReference.coffee"
    if (age != null && age <= content.int("$ref.childMaxAge", 12)) return 0
    if (age != null && age <= content.int("$ref.teenMaxAge", 17)) {
        val mg = ((weightKg ?: content.number("$ref.teenDefaultWeightKg", 50.0)) * content.number("$ref.teenMgPerKg", 2.5))
            .coerceAtMost(content.number("$ref.teenMgCap", 100.0))
        return (mg / content.number("$ref.mgPerCup", 95.0)).roundToInt().coerceIn(0, content.int("$ref.teenMaxCups", 1))
    }
    return content.int("$ref.adultCups", 4)
}

/** First band (sorted by maxAge) whose maxAge covers [age]; [fallback] when age is unknown. */
private fun ageBand(content: HealthContent, path: String, age: Int?, fallback: Double): Double {
    if (age == null) return fallback
    val bands = content.objects("$path.bands")
        .mapNotNull { b ->
            val maxAge = b["maxAge"]?.toString()?.toDoubleOrNull()?.toInt() ?: return@mapNotNull null
            val value = b["value"]?.toString()?.toDoubleOrNull() ?: return@mapNotNull null
            maxAge to value
        }
        .sortedBy { it.first }
    return bands.firstOrNull { age <= it.first }?.second ?: bands.lastOrNull()?.second ?: fallback
}
