package com.health.lifeplus.widget

import com.health.lifeplus.data.local.WidgetInstanceEntity
import com.health.lifeplus.data.preferences.AppEnvironment

const val WIDGET_DESIGNER_TEMPLATE_ID = -1

enum class WidgetLayoutSize {
    SMALL,
    MEDIUM,
    LARGE,
}

enum class WidgetSurfaceStyle {
    GLASS,
    SOFT,
    SOLID,
}

data class WidgetConfig(
    val layoutSize: WidgetLayoutSize = WidgetLayoutSize.MEDIUM,
    val style: WidgetSurfaceStyle = WidgetSurfaceStyle.GLASS,
    val palette: String = AppEnvironment.LIGHT.name,
    val opacityPercent: Int = 88,
    val profileMode: String = "active",
    val profileId: Long? = null,
    val itemIds: List<Long> = emptyList(),
    val showProgress: Boolean = true,
    val showDate: Boolean = true,
    val showActions: Boolean = true,
)

fun WidgetInstanceEntity.toConfig(): WidgetConfig {
    val parts = style.split(':')
    val surface = parts.getOrNull(0)?.let {
        runCatching { WidgetSurfaceStyle.valueOf(it.uppercase()) }.getOrNull()
    } ?: WidgetSurfaceStyle.GLASS
    val size = parts.getOrNull(1)?.let {
        runCatching { WidgetLayoutSize.valueOf(it.uppercase()) }.getOrNull()
    } ?: WidgetLayoutSize.MEDIUM
    val opacity = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(40, 100) ?: 88
    val showProgress = parts.getOrNull(3)?.toIntOrNull() != 0
    val showDate = parts.getOrNull(4)?.toIntOrNull() != 0
    val showActions = parts.getOrNull(5)?.toIntOrNull() != 0
    val ids = itemIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull() }
    val fixedProfile = profileId ?: profileMode.removePrefix("fixed:").toLongOrNull()
    return WidgetConfig(
        layoutSize = size,
        style = surface,
        palette = storedWidgetEnvironment(palette).name,
        opacityPercent = opacity,
        profileMode = if (profileMode.startsWith("fixed")) "fixed" else "active",
        profileId = fixedProfile,
        itemIds = ids,
        showProgress = showProgress,
        showDate = showDate,
        showActions = showActions,
    )
}

fun WidgetConfig.toEntity(appWidgetId: Int): WidgetInstanceEntity {
    val mode = if (profileMode == "fixed" && profileId != null) {
        "fixed:$profileId"
    } else {
        "active"
    }
    val flags = listOf(
        if (showProgress) 1 else 0,
        if (showDate) 1 else 0,
        if (showActions) 1 else 0,
    ).joinToString(":")
    return WidgetInstanceEntity(
        appWidgetId = appWidgetId,
        profileMode = mode,
        profileId = if (mode.startsWith("fixed")) profileId else null,
        itemIdsCsv = itemIds.joinToString(","),
        palette = storedWidgetEnvironment(palette).name,
        style = "${style.name.lowercase()}:${layoutSize.name.lowercase()}:" +
            "${opacityPercent.coerceIn(40, 100)}:$flags",
    )
}

fun storedWidgetEnvironment(value: String?): AppEnvironment {
    AppEnvironment.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }?.let { return it }
    return when (value?.uppercase()) {
        "SUNSET" -> AppEnvironment.SUMMER
        "TWILIGHT" -> AppEnvironment.GIRL
        "FOREST" -> AppEnvironment.SPRING
        "OCEAN" -> AppEnvironment.BOY
        "AURORA" -> AppEnvironment.WINTER
        else -> AppEnvironment.LIGHT
    }
}
