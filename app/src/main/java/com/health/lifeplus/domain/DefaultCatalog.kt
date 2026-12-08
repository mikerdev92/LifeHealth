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
        next("cigarettes", "Cigarettes", "cigarettes", "cigarettes", "smoking", ItemType.COUNT, unit = "times", step = 1.0, goal = 5.0, goalType = GoalType.MAXIMUM, enabled = true),
        next("steps", "Steps", "steps", "steps", "activity", ItemType.COUNT, unit = "steps", step = 1000.0, goal = 8000.0, goalType = GoalType.MINIMUM, enabled = true, grouped = true),
        next("sleep", "Sleep", "sleep", "sleep", "sleep", ItemType.DURATION, unit = "min", step = 15.0, goal = 480.0, goalType = GoalType.MINIMUM, enabled = true, fallback = 480),
        next("reading", "Reading", "reading", "reading", "digital", ItemType.DURATION, unit = "min", step = 5.0, goal = 30.0, goalType = GoalType.MINIMUM, enabled = true),
        next("milk", "Milk", "water", "teal", "drinks", ItemType.QUANTITY, unit = "cups", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("fizzy", "Fizzy drinks", "coffee", "coral", "drinks", ItemType.QUANTITY, unit = "cups", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("juice", "Juice", "water", "pink", "drinks", ItemType.QUANTITY, unit = "cups", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("rice", "Rice", "meal", "coffee", "meals", ItemType.COUNT, unit = "servings", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("bread", "Bread", "meal", "coffee", "meals", ItemType.COUNT, unit = "servings", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("snacks", "Snacks", "meal", "coral", "meals", ItemType.COUNT, unit = "servings", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("bodybuilding", "Bodybuilding", "steps", "steps", "activity", ItemType.DURATION, unit = "min", step = 5.0, goal = 45.0, goalType = GoalType.MINIMUM, enabled = false, fallback = 45),
        next("exercise", "Health exercise", "steps", "steps", "activity", ItemType.DURATION, unit = "min", step = 5.0, goal = 30.0, goalType = GoalType.MINIMUM, enabled = false),
        next("bowel", "Bowel movements", "event", "teal", "body", ItemType.EVENT, unit = "times", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("urination", "Urination", "event", "water", "body", ItemType.EVENT, unit = "times", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("sauna", "Sauna", "care", "coral", "care", ItemType.DURATION, unit = "min", step = 5.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("foot", "Foot massage", "care", "pink", "care", ItemType.DURATION, unit = "min", step = 5.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("massage", "Body massage", "care", "pink", "care", ItemType.DURATION, unit = "min", step = 5.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("facial", "Facial", "care", "pink", "care", ItemType.DURATION, unit = "min", step = 5.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("season", "Season", "spark", "teal", "environment", ItemType.SELECTION, aggregation = Aggregation.LATEST, unit = "", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("weather", "Weather", "spark", "water", "environment", ItemType.SELECTION, aggregation = Aggregation.LATEST, unit = "", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("screen", "Screen-on", "reading", "reading", "digital", ItemType.DURATION, unit = "min", step = 5.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("calls", "Phone calls", "note", "teal", "digital", ItemType.COUNT, unit = "count", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("messages", "Sent messages", "note", "reading", "digital", ItemType.COUNT, unit = "count", step = 1.0, goal = null, goalType = GoalType.NONE, enabled = false),
        next("weight", "Weight", "event", "coral", "measurements", ItemType.QUANTITY, aggregation = Aggregation.LATEST, unit = "kg", step = 0.1, goal = null, goalType = GoalType.NONE, enabled = false, decimals = 1),
    )
}
