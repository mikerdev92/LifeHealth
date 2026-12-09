package com.health.lifeplus.domain

private const val CUSTOM_GOAL_KEY = "custom_goal"
private const val CUSTOM_GOAL_VALUE = "1"

fun String?.hasCustomGoalMarker(): Boolean =
    decodeHabitNotes(this).containsKey(CUSTOM_GOAL_KEY)

fun String?.withCustomGoalMarker(): String {
    val notes = decodeHabitNotes(this).toMutableMap()
    notes[CUSTOM_GOAL_KEY] = CUSTOM_GOAL_VALUE
    return encodeHabitNotes(notes)
}

fun String?.withoutCustomGoalMarker(): String {
    val notes = decodeHabitNotes(this).toMutableMap()
    notes.remove(CUSTOM_GOAL_KEY)
    return encodeHabitNotes(notes)
}
