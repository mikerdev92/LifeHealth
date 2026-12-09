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
    "drinks" -> "Drinks"
    "smoking" -> "Smoking"
    "meals" -> "Meals"
    "activity" -> "Physical activity"
    "sleep" -> "Sleep"
    "body" -> "Body functions"
    "care" -> "Personal care"
    "environment" -> "Environment"
    "digital" -> "Digital habits"
    "measurements" -> "Body measurements"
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
