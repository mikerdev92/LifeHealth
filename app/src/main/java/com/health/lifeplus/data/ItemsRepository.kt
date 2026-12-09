package com.health.lifeplus.data

import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import com.health.lifeplus.domain.model.ItemType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class ItemsRepository @Inject constructor(
    private val database: LifePlusDatabase,
) {
    fun observeEnabled(profileId: Long): Flow<List<TrackingItemEntity>> =
        database.items().observeEnabled(profileId)
    suspend fun get(itemId: Long): TrackingItemEntity? = database.items().get(itemId)

    suspend fun update(item: TrackingItemEntity) {
        database.items().update(item)
    }

    suspend fun setArchived(profileId: Long, itemId: Long, archived: Boolean) {
        database.items().setArchived(profileId, itemId, archived)
    }

    suspend fun delete(profileId: Long, itemId: Long) {
        database.items().delete(profileId, itemId)
    }

    /** Creates a custom habit. Disabled until a goal is set. */
    suspend fun createCustomHabit(
        profileId: Long,
        category: String,
        title: String = "New habit",
        iconKey: String = "water_droplet",
        colorKey: String = "teal",
        step: Double = 1.0,
        goal: Double? = null,
        enabled: Boolean = false,
        notes: String = "",
    ): Long {
        val sort = database.items().maxSortOrder(profileId) + 1
        val hasGoal = goal != null
        return database.items().insert(
            TrackingItemEntity(
                profileId = profileId,
                title = title.trim().ifEmpty { "New habit" },
                iconKey = iconKey,
                colorKey = colorKey,
                category = category.trim().lowercase().ifEmpty { "digital" },
                type = ItemType.COUNT.name,
                aggregation = Aggregation.SUM.name,
                unitLabel = "times",
                step = step,
                goal = goal,
                goalMax = null,
                goalType = GoalType.MINIMUM.name,
                minValue = 0.0,
                maxValue = null,
                decimals = 0,
                sortOrder = sort,
                enabled = enabled && hasGoal,
                archived = false,
                showOnWidget = enabled && hasGoal,
                includeInAnalytics = true,
                notes = notes,
                fallbackMaxMinutes = null,
                builtInKey = null,
                groupedNumbers = false,
            ),
        )
    }
}