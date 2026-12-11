package com.health.lifeplus.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyTargetsTest {
    @Test
    fun waterScalesWithWeightAndGender() {
        val female = calculateDailyTargets(
            ProfileMetrics(
                gender = "female",
                birthDate = LocalDate.of(1995, 5, 1),
                heightCm = 165.0,
                weightKg = 60.0,
                asOf = LocalDate.of(2026, 5, 1),
            ),
            TestContent.bundled,
        )
        val male = calculateDailyTargets(
            ProfileMetrics(
                gender = "male",
                birthDate = LocalDate.of(1995, 5, 1),
                heightCm = 180.0,
                weightKg = 80.0,
                asOf = LocalDate.of(2026, 5, 1),
            ),
            TestContent.bundled,
        )
        assertEquals(8.0, female.waterCups, 0.0)
        assertEquals(12.0, male.waterCups, 0.0)
        assertEquals(0.0, female.cigarettes, 0.0)
        assertEquals(4.0, male.coffeeCups, 0.0)
    }

    @Test
    fun stepsAndSleepFollowAgeBands() {
        val teen = calculateDailyTargets(
            ProfileMetrics(
                gender = "other",
                birthDate = LocalDate.of(2010, 1, 1),
                heightCm = 170.0,
                weightKg = 55.0,
                asOf = LocalDate.of(2026, 1, 1),
            ),
            TestContent.bundled,
        )
        val senior = calculateDailyTargets(
            ProfileMetrics(
                gender = "other",
                birthDate = LocalDate.of(1955, 1, 1),
                heightCm = 170.0,
                weightKg = 70.0,
                asOf = LocalDate.of(2026, 1, 1),
            ),
            TestContent.bundled,
        )
        assertEquals(11_000.0, teen.steps, 0.0)
        assertEquals(9.0 * 60.0, teen.sleepMinutes, 0.0)
        assertEquals(7_000.0, senior.steps, 0.0)
        assertTrue(senior.sleepMinutes <= 8.0 * 60.0)
    }
}
