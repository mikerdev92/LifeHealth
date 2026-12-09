package com.health.lifeplus.widget

import java.util.concurrent.ConcurrentHashMap

/** Short-lived display overrides so the home widget can animate progress after −/+. */
object WidgetAnimStore {
    data class Pulse(
        val displayPercent: Int,
        val untilEpochMs: Long,
    )

    private val pulses = ConcurrentHashMap<Long, Pulse>()

    @Volatile
    var generation: Long = 0L
        private set

    fun bump() {
        generation = System.currentTimeMillis()
    }

    fun setPulse(itemId: Long, percent: Int, durationMs: Long = 700L) {
        pulses[itemId] = Pulse(
            displayPercent = percent.coerceIn(0, 100),
            untilEpochMs = System.currentTimeMillis() + durationMs,
        )
        bump()
    }

    fun displayPercent(itemId: Long, realPercent: Int?): Int? {
        val pulse = pulses[itemId] ?: return realPercent
        if (System.currentTimeMillis() > pulse.untilEpochMs) {
            pulses.remove(itemId, pulse)
            return realPercent
        }
        return pulse.displayPercent
    }

    fun shinePhase(): Int = ((System.currentTimeMillis() / 450L) % 5L).toInt()
}
