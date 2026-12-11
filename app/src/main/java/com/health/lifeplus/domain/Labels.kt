package com.health.lifeplus.domain

import com.health.lifeplus.data.text.AppText
import kotlin.math.abs

/**
 * Small labels that are not in strings.xml (categories, themes, icon names, built-in habit
 * names, units). Each reads its `label.*` row from the text database; the English
 * argument is only used if the row is missing.
 */
object Labels {
    fun text(key: String, english: String): String = AppText.text("label.$key", english)

    private val defaultTitles: Map<String, String> by lazy {
        defaultCatalog().associate { it.builtInKey to it.title }
    }

    /**
     * Built-in habits keep their stored English name in the database; show the
     * translated name unless the user renamed the habit.
     */
    fun habitTitle(builtInKey: String?, title: String): String {
        val key = builtInKey ?: return title
        val english = defaultTitles[key] ?: return title
        return if (title.equals(english, ignoreCase = true)) text("habit.$key", title) else title
    }

    /** Unit after a number, e.g. "1 cup" / "3 cups" / "3 杯". */
    fun unit(unit: String, value: Double): String {
        val one = abs(value - 1.0) < GOAL_EPSILON
        if (one) AppText["label.unit.$unit#one"]?.let { return it }
        return text("unit.$unit", if (one) englishSingular(unit) else unit)
    }

    private fun englishSingular(unit: String) = when (unit) {
        "cups" -> "cup"
        "steps" -> "step"
        "servings" -> "serving"
        else -> unit
    }

    fun duration(hours: Int, minutes: Int): String = when {
        hours > 0 && minutes > 0 -> HealthContent.fill(text("duration.hm", "{h} h {m} m"), mapOf("h" to hours, "m" to minutes))
        hours > 0 -> HealthContent.fill(text("duration.h", "{h} h"), mapOf("h" to hours))
        else -> HealthContent.fill(text("duration.m", "{m} m"), mapOf("m" to minutes))
    }
}
