package com.health.lifeplus.data

import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.TrackingItemEntity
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
}