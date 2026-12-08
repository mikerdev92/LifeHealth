package com.health.lifeplus.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id ASC LIMIT 1")
    suspend fun first(): ProfileEntity?

    @Insert
    suspend fun insert(profile: ProfileEntity): Long
}

@Dao
interface TrackingItemDao {
    @Query(
        "SELECT * FROM tracking_items WHERE profileId = :profileId AND enabled = 1 AND archived = 0 " +
            "ORDER BY sortOrder ASC, id ASC",
    )
    fun observeEnabled(profileId: Long): Flow<List<TrackingItemEntity>>

    @Query(
        "SELECT * FROM tracking_items WHERE profileId = :profileId AND archived = 0 " +
            "ORDER BY sortOrder ASC, id ASC",
    )
    fun observeCatalog(profileId: Long): Flow<List<TrackingItemEntity>>

    @Query("SELECT * FROM tracking_items WHERE id = :id")
    suspend fun get(id: Long): TrackingItemEntity?

    @Query(
        "UPDATE tracking_items SET enabled = :enabled, showOnWidget = :enabled " +
            "WHERE id = :id AND profileId = :profileId",
    )
    suspend fun setEnabled(profileId: Long, id: Long, enabled: Boolean)

    @Insert
    suspend fun insertAll(items: List<TrackingItemEntity>)
}

@Dao
interface RecordDao {
    @Query(
        "SELECT * FROM records WHERE profileId = :profileId AND localDate = :localDate " +
            "ORDER BY localTime ASC, id ASC",
    )
    fun observeDay(profileId: Long, localDate: String): Flow<List<RecordEntity>>

    @Query(
        "SELECT * FROM records WHERE profileId = :profileId AND localDate = :localDate AND itemId = :itemId " +
            "ORDER BY localTime ASC, id ASC",
    )
    suspend fun forItemDay(profileId: Long, localDate: String, itemId: Long): List<RecordEntity>

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun get(id: Long): RecordEntity?

    @Insert
    suspend fun insert(record: RecordEntity): Long

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE records SET value = :value WHERE id = :id")
    suspend fun updateValue(id: Long, value: Double)
}

@Dao
interface HabitNoteDao {
    @Query("SELECT * FROM habit_notes WHERE profileId = :profileId AND localDate = :localDate LIMIT 1")
    fun observe(profileId: Long, localDate: String): Flow<HabitNoteEntity?>

    @Query("SELECT * FROM habit_notes WHERE profileId = :profileId AND localDate = :localDate LIMIT 1")
    suspend fun get(profileId: Long, localDate: String): HabitNoteEntity?

    @Insert
    suspend fun insert(note: HabitNoteEntity): Long

    @Update
    suspend fun update(note: HabitNoteEntity)

    @Query("DELETE FROM habit_notes WHERE profileId = :profileId AND localDate = :localDate")
    suspend fun deleteDay(profileId: Long, localDate: String)
}
