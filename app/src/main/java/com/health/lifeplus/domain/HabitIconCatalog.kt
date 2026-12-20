package com.health.lifeplus.domain

import androidx.annotation.DrawableRes
import com.health.lifeplus.R

data class HabitIconOption(
    val key: String,
    @DrawableRes val resId: Int,
    private val englishLabel: String,
) {
    /** Name in the chosen language (`label_icon_<key>` in strings.xml). */
    val label: String get() = Labels.text("icon.$key", englishLabel)
}

/** Icons from Details/icons, selectable when creating or editing a habit. */
val HabitIconOptions: List<HabitIconOption> = listOf(
    HabitIconOption("water_droplet", R.drawable.ic_habit_water_droplet, "Water"),
    HabitIconOption("coffee_cup", R.drawable.ic_habit_coffee_cup, "Coffee"),
    HabitIconOption("cigarette", R.drawable.ic_habit_cigarette, "Cigarette"),
    HabitIconOption("sleep", R.drawable.ic_habit_sleep, "Sleep"),
    HabitIconOption("steps", R.drawable.ic_habit_steps, "Steps"),
    HabitIconOption("heart_health", R.drawable.ic_habit_heart_health, "Heart"),
    HabitIconOption("calories_fire", R.drawable.ic_habit_calories_fire, "Calories"),
    HabitIconOption("weight", R.drawable.ic_habit_weight, "Weight"),
    HabitIconOption("reading_book", R.drawable.ic_habit_reading_book, "Reading"),
    HabitIconOption("bell_reminder", R.drawable.ic_habit_bell_reminder, "Reminder"),
    HabitIconOption("plant_sprout", R.drawable.ic_habit_plant_sprout, "Sprout"),
    HabitIconOption("plus_add", R.drawable.ic_habit_plus_add, "Plus"),
    HabitIconOption("home", R.drawable.ic_habit_home, "Home"),
    HabitIconOption("analytics_chart", R.drawable.ic_habit_analytics_chart, "Chart"),
    HabitIconOption("settings_gear", R.drawable.ic_habit_settings_gear, "Settings"),
    HabitIconOption("meditation", R.drawable.ic_habit_meditation, "Meditation"),
    HabitIconOption("star_achievement", R.drawable.ic_habit_star_achievement, "Star"),
    HabitIconOption("calendar", R.drawable.ic_habit_calendar, "Calendar"),
    HabitIconOption("profile_user", R.drawable.ic_habit_profile_user, "Profile"),
    HabitIconOption("moon", R.drawable.ic_habit_moon, "Moon"),
    HabitIconOption("clock", R.drawable.ic_habit_clock, "Clock"),
    HabitIconOption("checkmark", R.drawable.ic_habit_checkmark, "Check"),
    HabitIconOption("blood_pressure", R.drawable.ic_habit_blood_pressure, "Blood"),
)

@DrawableRes
fun habitIconRes(key: String): Int? {
    HabitIconOptions.firstOrNull { it.key == key }?.let { return it.resId }
    // Legacy built-in keys used by the default catalog.
    return when (key) {
        "water" -> R.drawable.ic_habit_water_droplet
        "coffee" -> R.drawable.ic_habit_coffee_cup
        "cigarettes" -> R.drawable.ic_habit_cigarette
        "steps" -> R.drawable.ic_habit_steps
        "sleep" -> R.drawable.ic_habit_sleep
        "reading" -> R.drawable.ic_habit_reading_book
        "moon" -> R.drawable.ic_habit_moon
        "person" -> R.drawable.ic_habit_profile_user
        "clock" -> R.drawable.ic_habit_clock
        "spark" -> R.drawable.ic_habit_star_achievement
        "note" -> R.drawable.ic_habit_bell_reminder
        "leaf" -> R.drawable.ic_habit_plant_sprout
        "plus" -> R.drawable.ic_habit_plus_add
        "home" -> R.drawable.ic_habit_home
        "stats" -> R.drawable.ic_habit_analytics_chart
        "settings" -> R.drawable.ic_habit_settings_gear
        "check" -> R.drawable.ic_habit_checkmark
        "calendar" -> R.drawable.ic_habit_calendar
        else -> null
    }
}
