package com.health.lifeplus.data

import com.health.lifeplus.domain.CatalogItem
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.domain.model.ItemType

fun CatalogItem.toEntity(profileId: Long) = TrackingItemEntity(
    profileId = profileId,
    title = title,
    iconKey = iconKey,
    colorKey = colorKey,
    category = category,
    type = type.name,
    aggregation = aggregation.name,
    unitLabel = unitLabel,
    step = step,
    goal = goal,
    goalMax = null,
    goalType = goalType.name,
    minValue = min,
    maxValue = max,
    decimals = decimals,
    sortOrder = sortOrder,
    enabled = enabled,
    archived = false,
    showOnWidget = enabled,
    includeInAnalytics = true,
    notes = "",
    fallbackMaxMinutes = fallbackMaxMinutes,
    builtInKey = builtInKey,
    groupedNumbers = grouped,
)

fun TrackingItemEntity.isDuration(): Boolean = type == ItemType.DURATION.name
