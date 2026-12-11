package com.health.lifeplus.data.text

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Every text the app shows, one row per language (SQLite file `lifeplus_text.db`).
 *
 * Keys:
 * - `ui.<name>`: screen text (the names match res/values/strings.xml); plurals use
 *   `ui.<name>#one` / `ui.<name>#other`.
 * - `insights.*`, `habitPage.*`: Insights alerts and habit page advice.
 * - `healthReference.*`: the Daily Health Targets reference (text and numbers).
 * - `label.*`: categories, themes, icons, built-in habit names and units.
 *
 * A missing row in the chosen language falls back to the English (`en`) row.
 * `seed_value` remembers what the bundled database said, so an app update can refresh
 * texts you have not edited on the device without overwriting ones you have.
 */
@Entity(tableName = "app_text", primaryKeys = ["lang", "key"])
data class AppTextEntity(
    val lang: String,
    val key: String,
    val value: String,
    @ColumnInfo(name = "seed_value") val seedValue: String? = null,
)

@Entity(tableName = "languages")
data class LanguageEntity(
    @PrimaryKey val code: String,
    /** Name shown in the language picker, in that language (e.g. "中文"). */
    val name: String,
    /** BCP-47 tag used for dates and numbers, e.g. "zh-CN". */
    @ColumnInfo(name = "locale_tag") val localeTag: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

@Entity(tableName = "text_meta")
data class TextMetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Dao
interface TextDao {
    @Query("SELECT * FROM app_text WHERE lang = :lang")
    suspend fun forLanguage(lang: String): List<AppTextEntity>

    @Query("SELECT * FROM app_text")
    suspend fun all(): List<AppTextEntity>

    @Upsert
    suspend fun upsertTexts(rows: List<AppTextEntity>)

    @Query("SELECT * FROM languages ORDER BY sort_order, code")
    suspend fun languages(): List<LanguageEntity>

    @Upsert
    suspend fun upsertLanguages(rows: List<LanguageEntity>)

    @Query("SELECT value FROM text_meta WHERE `key` = :key")
    suspend fun meta(key: String): String?

    @Upsert
    suspend fun putMeta(row: TextMetaEntity)

    /** Emits again whenever any text or language row changes (Room invalidation). */
    @Query("SELECT (SELECT COUNT(*) FROM app_text) + (SELECT COUNT(*) FROM languages) + (SELECT COUNT(*) FROM text_meta)")
    fun observeChanges(): Flow<Int>
}

@Database(
    entities = [AppTextEntity::class, LanguageEntity::class, TextMetaEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TextDatabase : RoomDatabase() {
    abstract fun texts(): TextDao

    companion object {
        const val NAME = "lifeplus_text.db"
    }
}
