package com.health.lifeplus.data

data class CatalogHabit(
    val id: Long,
    val builtInKey: String?,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val category: String,
    val enabled: Boolean,
    val goal: Double? = null,
    val unitLabel: String = "",
)
