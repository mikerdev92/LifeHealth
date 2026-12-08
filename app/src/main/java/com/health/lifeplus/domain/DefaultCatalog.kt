package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import com.health.lifeplus.domain.model.ItemType

data class CatalogItem(
    val builtInKey: String,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val category: String,
    val type: ItemType,
    val aggregation: Aggregation,
    val unitLabel: String,
    val step: Double,
    val goal: Double?,
    val goalType: GoalType,
    val min: Double = 0.0,
    val max: Double? = null,
    val decimals: Int = 0,
    val enabled: Boolean,
    val sortOrder: Int,
    val fallbackMaxMinutes: Int? = null,
    val grouped: Boolean = false,
)

fun defaultCatalog(): List<CatalogItem> {
    var order = 0
    fun next(
        key: String,
        title: String,
        icon: String,
        color: String,
        category: String,
        type: ItemType,
        aggregation: Aggregation = Aggregation.SUM,
        unit: String,
        step: Double,
        goal: Double?,
        goalType: GoalType,
        enabled: Boolean,
        decimals: Int = 0,
        fallback: Int? = null,
        grouped: Boolean = false,
    ): CatalogItem = CatalogItem(
        builtInKey = key,
        title = title,
        iconKey = icon,
        colorKey = color,
        category = category,
        type = type,
        aggregation = aggregation,
        unitLabel = unit,
        step = step,
        goal = goal,
        goalType = goalType,
        decimals = decimals,
        enabled = enabled,
        sortOrder = order++,
        fallbackMaxMinutes = fallback,
        grouped = grouped,
    )

    return listOf(
        next("water", "Water", "water", "water", "drinks", ItemType.QUANTITY, unit = "cups", step = 1.0, goal = 8.0, goalType = GoalType.MINIMUM, enabled = true),
        next("coffee", "Coffee", "coffee", "coffee", "drinks", ItemType.QUANTITY, unit = "cups", step = 1.0, goal = 4.0, goalType = GoalType.MAXIMUM, enabled = true),
        next("cigarettes", "Cigarettes", "cigarettes", "cigarettes", "smoking", ItemType.COUNT, unit = "times", step = 1.0, goal = 0.0, goalType = GoalType.MAXIMUM, enabled = true),
        next("steps", "Steps", "steps", "steps", "activity", ItemType.COUNT, unit = "steps", step = 1000.0, goal = 8000.0, goalType = GoalType.MINIMUM, enabled = true, grouped = true),
        next("sleep", "Sleep", "sleep", "sleep", "sleep", ItemType.DURATION, unit = "min", step = 15.0, goal = 480.0, goalType = GoalType.MINIMUM, enabled = true, fallback = 480),
        next("reading", "Reading", "reading", "reading", "digital", ItemType.DURATION, unit = "min", step = 5.0, goal = 30.0, goalType = GoalType.MINIMUM, enabled = true),
        next("calls", "Calls", "person", "coral", "digital", ItemType.COUNT, unit = "times", step = 1.0, goal = 20.0, goalType = GoalType.MAXIMUM, enabled = true),
        next("call_minutes", "Call time", "clock", "coral", "digital", ItemType.DURATION, unit = "min", step = 1.0, goal = 60.0, goalType = GoalType.MAXIMUM, enabled = true, decimals = 0),
        next("messages", "Messages", "note", "steps", "digital", ItemType.COUNT, unit = "times", step = 1.0, goal = 40.0, goalType = GoalType.MAXIMUM, enabled = true),
        next("screen", "Screen on", "spark", "sleep", "digital", ItemType.DURATION, unit = "min", step = 5.0, goal = 180.0, goalType = GoalType.MAXIMUM, enabled = true),
    )
}
