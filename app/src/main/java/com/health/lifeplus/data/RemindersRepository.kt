package com.health.lifeplus.data

import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.ReminderEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class RemindersRepository @Inject constructor(
    private val database: LifePlusDatabase,
) {
    fun observe(profileId: Long): Flow<List<ReminderEntity>> =
        database.reminders().observe(profileId)

    suspend fun insert(reminder: ReminderEntity): Long = database.reminders().insert(reminder)

    suspend fun update(reminder: ReminderEntity) {
        database.reminders().update(reminder)
    }

    suspend fun delete(profileId: Long, id: Long) {
        database.reminders().delete(profileId, id)
    }

    suspend fun get(id: Long): ReminderEntity? = database.reminders().get(id)

    suspend fun all(): List<ReminderEntity> = database.reminders().all()

    suspend fun allForProfile(profileId: Long): List<ReminderEntity> =
        database.reminders().all().filter { it.profileId == profileId }

    suspend fun allEnabled(): List<ReminderEntity> = database.reminders().all().filter { it.enabled }
}