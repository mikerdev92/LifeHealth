package com.health.lifeplus.data.local

import androidx.room.Dao
import androidx.room.OnConflictStrategy
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id ASC LIMIT 1")
    suspend fun first(): ProfileEntity?

    @Query("SELECT * FROM profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: Long): ProfileEntity?

    @Query("SELECT id FROM profiles")
    suspend fun allIds(): List<Long>

    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Update
    suspend fun update(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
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
    fun observeById(id: Long): Flow<TrackingItemEntity?>

    @Query("SELECT * FROM tracking_items WHERE id = :id")
    suspend fun get(id: Long): TrackingItemEntity?

    @Query(
        "SELECT * FROM tracking_items WHERE profileId = :profileId ORDER BY sortOrder ASC, id ASC",
    )
    suspend fun allForProfile(profileId: Long): List<TrackingItemEntity>

    @Query(
        "SELECT * FROM tracking_items WHERE profileId = :profileId AND builtInKey = :key LIMIT 1",
    )
    suspend fun byBuiltInKey(profileId: Long, key: String): TrackingItemEntity?

    @Query(
        "UPDATE tracking_items SET enabled = :enabled, showOnWidget = :enabled " +
            "WHERE id = :id AND profileId = :profileId",
    )
    suspend fun setEnabled(profileId: Long, id: Long, enabled: Boolean)

    @Insert
    suspend fun insertAll(items: List<TrackingItemEntity>)

    @Insert
    suspend fun insert(item: TrackingItemEntity): Long

    @Update
    suspend fun update(item: TrackingItemEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM tracking_items WHERE profileId = :profileId")
    suspend fun maxSortOrder(profileId: Long): Int

    @Query(
        "UPDATE tracking_items SET archived = :archived, enabled = CASE WHEN :archived = 1 THEN 0 ELSE enabled END " +
            "WHERE id = :id AND profileId = :profileId",
    )
    suspend fun setArchived(profileId: Long, id: Long, archived: Boolean)

    @Query("DELETE FROM tracking_items WHERE id = :id AND profileId = :profileId")
    suspend fun delete(profileId: Long, id: Long)

    @Query("DELETE FROM tracking_items WHERE builtInKey IS NOT NULL AND builtInKey NOT IN (:keep)")
    suspend fun deleteBuiltInsExcept(keep: List<String>)
}

@Dao
interface RecordDao {
    @Query(
        "SELECT * FROM records WHERE profileId = :profileId AND localDate = :localDate " +
            "ORDER BY localTime ASC, id ASC",
    )
    fun observeDay(profileId: Long, localDate: String): Flow<List<RecordEntity>>

    /** One day's records, read once (Home keeps them in memory). */
    @Query(
        "SELECT * FROM records WHERE profileId = :profileId AND localDate = :localDate " +
            "ORDER BY localTime ASC, id ASC",
    )
    suspend fun forDay(profileId: Long, localDate: String): List<RecordEntity>

    /**
     * A tiny fingerprint of one day's records. Home watches this instead of the rows:
     * when it matches the in-memory copy (our own +/-), nothing is reloaded.
     */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(MAX(id), 0) AS maxId, COALESCE(SUM(id), 0) AS idSum, " +
            "TOTAL(value) AS valueSum FROM records WHERE profileId = :profileId AND localDate = :localDate",
    )
    fun observeDaySignature(profileId: Long, localDate: String): Flow<DaySignature>

    /** One-shot read of the same fingerprint (widget day copy check). */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(MAX(id), 0) AS maxId, COALESCE(SUM(id), 0) AS idSum, " +
            "TOTAL(value) AS valueSum FROM records WHERE profileId = :profileId AND localDate = :localDate",
    )
    suspend fun daySignature(profileId: Long, localDate: String): DaySignature

    @Query(
        "SELECT * FROM records WHERE profileId = :profileId AND localDate >= :fromDate AND localDate <= :toDate " +
            "ORDER BY localDate ASC, localTime ASC, id ASC",
    )
    fun observeRange(profileId: Long, fromDate: String, toDate: String): Flow<List<RecordEntity>>

    /**
     * Stats paging: only the columns the charts need, only for the habits on screen.
     * Uses the (profileId, localDate) index; order keeps "latest value" days correct.
     */
    @Query(
        "SELECT itemId, localDate, value FROM records WHERE profileId = :profileId " +
            "AND itemId IN (:itemIds) AND localDate >= :fromDate AND localDate <= :toDate " +
            "ORDER BY localDate ASC, localTime ASC, id ASC",
    )
    fun observeStatsValues(
        profileId: Long,
        itemIds: List<Long>,
        fromDate: String,
        toDate: String,
    ): Flow<List<StatsValueRow>>

    /** One habit's records over a date range (habit detail analysis). */
    @Query(
        "SELECT * FROM records WHERE profileId = :profileId AND itemId = :itemId " +
            "AND localDate >= :fromDate AND localDate <= :toDate ORDER BY localDate ASC, localTime ASC, id ASC",
    )
    fun observeItemRange(profileId: Long, itemId: Long, fromDate: String, toDate: String): Flow<List<RecordEntity>>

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

    @Query("DELETE FROM records WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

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

    @Query("DELETE FROM habit_notes WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("SELECT * FROM habit_notes WHERE profileId = :profileId ORDER BY localDate ASC")
    suspend fun allForProfile(profileId: Long): List<HabitNoteEntity>
}

@Dao
interface SessionDao {
    @Query(
        "SELECT * FROM sessions WHERE profileId = :profileId AND itemId = :itemId AND endEpochMillis IS NULL LIMIT 1",
    )
    suspend fun activeForItem(profileId: Long, itemId: Long): SessionEntity?

    @Query("SELECT * FROM sessions WHERE profileId = :profileId AND endEpochMillis IS NULL")
    fun observeActive(profileId: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: Long): SessionEntity?

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    @Query("SELECT * FROM sessions WHERE profileId = :profileId ORDER BY startEpochMillis DESC")
    suspend fun allForProfile(profileId: Long): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE profileId = :profileId AND needsConfirmation = 1")
    fun observeNeedsConfirmation(profileId: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE profileId = :profileId AND endEpochMillis IS NULL")
    suspend fun allActive(profileId: Long): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE profileId = :profileId AND itemId = :itemId ORDER BY startEpochMillis ASC")
    suspend fun allForItem(profileId: Long, itemId: Long): List<SessionEntity>

    @Query("DELETE FROM sessions WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE profileId = :profileId ORDER BY hour ASC, minute ASC, id ASC")
    fun observe(profileId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE profileId = :profileId AND itemId = :itemId ORDER BY hour ASC, minute ASC")
    fun observeForItem(profileId: Long, itemId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id AND profileId = :profileId")
    suspend fun delete(profileId: Long, id: Long)

    @Query("DELETE FROM reminders WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("SELECT * FROM reminders")
    suspend fun all(): List<ReminderEntity>
}

@Dao
interface WidgetInstanceDao {
    @Query("SELECT * FROM widget_instances WHERE appWidgetId = :appWidgetId")
    suspend fun get(appWidgetId: Int): WidgetInstanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(instance: WidgetInstanceEntity)

    @Query("DELETE FROM widget_instances WHERE appWidgetId = :appWidgetId")
    suspend fun delete(appWidgetId: Int)

    @Query("SELECT * FROM widget_instances")
    suspend fun all(): List<WidgetInstanceEntity>

    @Query("SELECT * FROM widget_instances WHERE appWidgetId = :id LIMIT 1")
    fun observe(id: Int): Flow<WidgetInstanceEntity?>
}

/** Fingerprint of one day's records (see RecordDao.observeDaySignature). */
data class DaySignature(
    val count: Int,
    val maxId: Long,
    val idSum: Long,
    val valueSum: Double,
)

/** One record reduced to what Stats needs (see RecordDao.observeStatsValues). */
data class StatsValueRow(
    val itemId: Long,
    val localDate: String,
    val value: Double,
)
