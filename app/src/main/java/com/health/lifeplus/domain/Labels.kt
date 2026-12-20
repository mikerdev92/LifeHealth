package com.health.lifeplus.domain

import com.health.lifeplus.R
import com.health.lifeplus.data.text.AppText
import kotlin.math.abs

/**
 * Small labels looked up by a stored key (categories, themes, icon names, built-in habit
 * names, units). The text is in strings.xml as `label_*`; the English argument is only used
 * for a key with no string.
 */
object Labels {
    internal val strings: Map<String, Int> = mapOf(
        "category.activity" to R.string.label_category_activity,
        "category.body" to R.string.label_category_body,
        "category.care" to R.string.label_category_care,
        "category.digital" to R.string.label_category_digital,
        "category.drinks" to R.string.label_category_drinks,
        "category.environment" to R.string.label_category_environment,
        "category.meals" to R.string.label_category_meals,
        "category.measurements" to R.string.label_category_measurements,
        "category.sleep" to R.string.label_category_sleep,
        "category.smoking" to R.string.label_category_smoking,
        "duration.h" to R.string.label_duration_h,
        "duration.hm" to R.string.label_duration_hm,
        "duration.m" to R.string.label_duration_m,
        "environment.AUTUMN" to R.string.label_environment_autumn,
        "environment.BOY" to R.string.label_environment_boy,
        "environment.DARK" to R.string.label_environment_dark,
        "environment.GIRL" to R.string.label_environment_girl,
        "environment.LIGHT" to R.string.label_environment_light,
        "environment.SPRING" to R.string.label_environment_spring,
        "environment.SUMMER" to R.string.label_environment_summer,
        "environment.WINTER" to R.string.label_environment_winter,
        "goal" to R.string.label_goal,
        "habit.call_minutes" to R.string.label_habit_call_minutes,
        "habit.calls" to R.string.label_habit_calls,
        "habit.cigarettes" to R.string.label_habit_cigarettes,
        "habit.coffee" to R.string.label_habit_coffee,
        "habit.messages" to R.string.label_habit_messages,
        "habit.reading" to R.string.label_habit_reading,
        "habit.screen" to R.string.label_habit_screen,
        "habit.sleep" to R.string.label_habit_sleep,
        "habit.steps" to R.string.label_habit_steps,
        "habit.water" to R.string.label_habit_water,
        "icon.analytics_chart" to R.string.label_icon_analytics_chart,
        "icon.bell_reminder" to R.string.label_icon_bell_reminder,
        "icon.blood_pressure" to R.string.label_icon_blood_pressure,
        "icon.calendar" to R.string.label_icon_calendar,
        "icon.calories_fire" to R.string.label_icon_calories_fire,
        "icon.checkmark" to R.string.label_icon_checkmark,
        "icon.cigarette" to R.string.label_icon_cigarette,
        "icon.clock" to R.string.label_icon_clock,
        "icon.coffee_cup" to R.string.label_icon_coffee_cup,
        "icon.heart_health" to R.string.label_icon_heart_health,
        "icon.home" to R.string.label_icon_home,
        "icon.meditation" to R.string.label_icon_meditation,
        "icon.moon" to R.string.label_icon_moon,
        "icon.plant_sprout" to R.string.label_icon_plant_sprout,
        "icon.plus_add" to R.string.label_icon_plus_add,
        "icon.profile_user" to R.string.label_icon_profile_user,
        "icon.reading_book" to R.string.label_icon_reading_book,
        "icon.settings_gear" to R.string.label_icon_settings_gear,
        "icon.sleep" to R.string.label_icon_sleep,
        "icon.star_achievement" to R.string.label_icon_star_achievement,
        "icon.steps" to R.string.label_icon_steps,
        "icon.water_droplet" to R.string.label_icon_water_droplet,
        "icon.weight" to R.string.label_icon_weight,
        "newHabit" to R.string.label_new_habit,
        "off" to R.string.label_off,
        "on" to R.string.label_on,
        "session" to R.string.label_session,
        "unit.cm" to R.string.label_unit_cm,
        "unit.kg" to R.string.label_unit_kg,
        "unit.min" to R.string.label_unit_min,
        "unit.ml" to R.string.label_unit_ml,
        "unit.times" to R.string.label_unit_times,
        "widgetTheme.BOY" to R.string.label_widget_theme_boy,
    )

    private val unitPlurals: Map<String, Int> = mapOf(
        "cups" to R.plurals.label_unit_cups,
        "servings" to R.plurals.label_unit_servings,
        "steps" to R.plurals.label_unit_steps,
    )

    fun text(key: String, english: String): String =
        strings[key]?.let { AppText.current.resources?.getString(it) } ?: english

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
        unitPlurals[unit]?.let { id ->
            AppText.current.resources?.let { return it.getQuantityString(id, if (one) 1 else 2) }
        }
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
