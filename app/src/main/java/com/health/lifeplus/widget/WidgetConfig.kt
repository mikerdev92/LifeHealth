package com.health.lifeplus.widget

import com.health.lifeplus.data.local.WidgetInstanceEntity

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
    val palette: String = "SUNSET",
    val profileMode: String = "active",
    val profileId: Long? = null,
    val itemIds: List<Long> = emptyList(),
)

fun WidgetInstanceEntity.toConfig(): WidgetConfig {
    val parts = style.split(':')
    val surface = parts.getOrNull(0)?.let {
        runCatching { WidgetSurfaceStyle.valueOf(it.uppercase()) }.getOrNull()
    } ?: WidgetSurfaceStyle.GLASS
    val size = parts.getOrNull(1)?.let {
        runCatching { WidgetLayoutSize.valueOf(it.uppercase()) }.getOrNull()
    } ?: WidgetLayoutSize.MEDIUM
    val ids = itemIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull() }
    val fixedProfile = profileId ?: profileMode.removePrefix("fixed:").toLongOrNull()
    return WidgetConfig(
        layoutSize = size,
        style = surface,
        palette = palette,
        profileMode = if (profileMode.startsWith("fixed")) "fixed" else profileMode,
        profileId = fixedProfile,
        itemIds = ids,
    )
}

fun WidgetConfig.toEntity(appWidgetId: Int): WidgetInstanceEntity = WidgetInstanceEntity(
    appWidgetId = appWidgetId,
    profileMode = if (profileId != null) "fixed:$profileId" else profileMode,
    profileId = profileId,
    itemIdsCsv = itemIds.joinToString(","),
    palette = palette,
    style = "${style.name.lowercase()}:${layoutSize.name.lowercase()}",
)