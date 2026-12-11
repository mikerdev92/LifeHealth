package com.health.lifeplus.data

import androidx.room.withTransaction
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

    /** Swaps sort order with the previous/next habit in the same category. */
    suspend fun moveWithinCategory(profileId: Long, itemId: Long, towardEarlier: Boolean) {
        val items = database.items().allForProfile(profileId).filter { !it.archived }
        val item = items.firstOrNull { it.id == itemId } ?: return
        val siblings = items
            .filter { it.category.equals(item.category, ignoreCase = true) }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val idx = siblings.indexOfFirst { it.id == itemId }
        val otherIdx = if (towardEarlier) idx - 1 else idx + 1
        if (idx < 0 || otherIdx !in siblings.indices) return
        val a = siblings[idx]
        val b = siblings[otherIdx]
        if (a.sortOrder == b.sortOrder) {
            val reordered = siblings.toMutableList()
            java.util.Collections.swap(reordered, idx, otherIdx)
            val base = siblings.minOf { it.sortOrder }
            reordered.forEachIndexed { i, habit ->
                if (habit.sortOrder != base + i) {
                    database.items().update(habit.copy(sortOrder = base + i))
                }
            }
        } else {
            database.items().update(a.copy(sortOrder = b.sortOrder))
            database.items().update(b.copy(sortOrder = a.sortOrder))
        }
    }

    /**
     * Writes a whole new order for the habits of one category in a single transaction
     * (used when a drag-and-drop finishes). The category keeps its existing sort slots.
     */
    suspend fun reorderWithinCategory(profileId: Long, orderedIds: List<Long>) {
        if (orderedIds.size < 2) return
        database.withTransaction {
            val items = database.items().allForProfile(profileId).filter { !it.archived }
            val byId = items.associateBy { it.id }
            val moving = orderedIds.mapNotNull { byId[it] }
            if (moving.size != orderedIds.size) return@withTransaction
            val slots = moving.map { it.sortOrder }.sorted().toMutableList()
            // Distinct slots keep the order stable even when old values collided.
            for (i in 1 until slots.size) {
                if (slots[i] <= slots[i - 1]) slots[i] = slots[i - 1] + 1
            }
            moving.forEachIndexed { i, habit ->
                if (habit.sortOrder != slots[i]) database.items().update(habit.copy(sortOrder = slots[i]))
            }
        }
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