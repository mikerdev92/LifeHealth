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

fun calculateDailyTargets(metrics: ProfileMetrics): PersonalizedDailyTargets {
    val age = metrics.ageYears
    val weight = metrics.weightKg?.takeIf { it > 0.0 }
    val gender = metrics.gender?.lowercase()

    val waterMl = when {
        weight != null -> weight * waterMlPerKg(gender)
        gender == "male" -> 3_000.0
        gender == "female" -> 2_200.0
        else -> 2_500.0
    }.coerceIn(1_600.0, 3_500.0)
    val waterCups = (waterMl / ML_PER_CUP).roundToInt().coerceIn(7, 15).toDouble()

    val coffeeCups = coffeeCupLimit(age, weight).toDouble()
    val steps = stepsForAge(age).toDouble()
    val sleepMinutes = sleepHoursForAge(age) * 60.0

    return PersonalizedDailyTargets(
        waterCups = waterCups,
        coffeeCups = coffeeCups,
        cigarettes = 0.0,
        steps = steps,
        sleepMinutes = sleepMinutes,
        readingMinutes = 30.0,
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

private fun waterMlPerKg(gender: String?): Double = when (gender) {
    "male" -> 35.0
    "female" -> 32.0
    else -> 33.0
}

private fun coffeeCupLimit(age: Int?, weightKg: Double?): Int {
    if (age != null && age < 13) return 0
    if (age != null && age <= 17) {
        val mg = ((weightKg ?: 50.0) * 2.5).coerceAtMost(100.0)
        return (mg / MG_PER_COFFEE_CUP).roundToInt().coerceIn(0, 1)
    }
    return 4
}

private fun stepsForAge(age: Int?): Int = when {
    age == null -> 8_000
    age <= 12 -> 12_000
    age <= 17 -> 11_000
    age <= 59 -> 9_000
    else -> 7_000
}

private fun sleepHoursForAge(age: Int?): Double = when {
    age == null -> 8.0
    age <= 2 -> 12.0
    age <= 5 -> 11.0
    age <= 12 -> 10.0
    age <= 17 -> 9.0
    age <= 60 -> 8.0
    age <= 64 -> 8.0
    else -> 7.5
}

private const val ML_PER_CUP = 240.0
private const val MG_PER_COFFEE_CUP = 95.0
