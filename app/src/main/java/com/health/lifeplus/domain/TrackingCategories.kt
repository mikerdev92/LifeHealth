package com.health.lifeplus.domain

/** Stable category order from LIFEPLUS_PROJECT_REQUIREMENTS.md. */
val TrackingCategoryOrder = listOf(
    "drinks",
    "smoking",
    "meals",
    "activity",
    "sleep",
    "body",
    "care",
    "environment",
    "digital",
    "measurements",
)

fun categoryDisplayTitle(category: String): String = when (category.lowercase()) {
    "drinks" -> Labels.text("category.drinks", "Drinks")
    "smoking" -> Labels.text("category.smoking", "Smoking")
    "meals" -> Labels.text("category.meals", "Meals")
    "activity" -> Labels.text("category.activity", "Physical activity")
    "sleep" -> Labels.text("category.sleep", "Sleep")
    "body" -> Labels.text("category.body", "Body functions")
    "care" -> Labels.text("category.care", "Personal care")
    "environment" -> Labels.text("category.environment", "Environment")
    "digital" -> Labels.text("category.digital", "Digital habits")
    "measurements" -> Labels.text("category.measurements", "Body measurements")
    else -> category.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

fun <T> groupByTrackingCategory(
    items: List<T>,
    categoryOf: (T) -> String,
    categoryOrder: List<String> = TrackingCategoryOrder,
): List<Pair<String, List<T>>> {
    val grouped = items.groupBy { categoryOf(it).lowercase() }
    val ordered = LinkedHashMap<String, List<T>>()
    categoryOrder.forEach { raw ->
        val key = raw.trim().lowercase()
        if (key.isEmpty()) return@forEach
        grouped[key]?.takeIf { it.isNotEmpty() }?.let { ordered[key] = it }
    }
    TrackingCategoryOrder.forEach { key ->
        grouped[key]?.takeIf { it.isNotEmpty() }?.let { ordered[key] = it }
    }
    grouped.forEach { (key, value) ->
        if (key !in ordered && value.isNotEmpty()) ordered[key] = value
    }
    return ordered.map { (key, value) -> key to value }
}
