package com.health.lifeplus.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val gender: String? = null,
    val birthDate: String? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val bloodGroup: String? = null,
    val metric: Boolean = true,
    /** Custom photo key (`file:…`) or null for the default avatar. */
    val avatarKey: String? = null,
)

@Entity(
    tableName = "tracking_items",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profileId")],
)
data class TrackingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val category: String,
    val type: String,
    val aggregation: String,
    val unitLabel: String,
    val step: Double,
    val goal: Double?,
    val goalMax: Double?,
    val goalType: String,
    val minValue: Double,
    val maxValue: Double?,
    val decimals: Int,
    val sortOrder: Int,
    val enabled: Boolean,
    val archived: Boolean,
    val showOnWidget: Boolean,
    val includeInAnalytics: Boolean,
    val notes: String,
    val fallbackMaxMinutes: Int?,
    val builtInKey: String?,
    val groupedNumbers: Boolean,
)

@Entity(
    tableName = "records",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TrackingItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profileId", "localDate"), Index("itemId")],
)
data class RecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val itemId: Long,
    val localDate: String,
    val localTime: String,
    val timeZone: String,
    val value: Double,
    val secondValue: Double?,
    val unitSnapshot: String,
    val source: String,
    val estimated: Boolean,
    val note: String?,
    val sessionId: Long?,
)

@Entity(
    tableName = "habit_notes",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profileId", "localDate"], unique = true)],
)
data class HabitNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val localDate: String,
    val text: String,
    val updatedAtEpochMillis: Long,
    val timeZone: String,
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TrackingItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profileId"), Index("itemId")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val itemId: Long,
    val startEpochMillis: Long,
    val endEpochMillis: Long?,
    val timeZone: String,
    val estimated: Boolean,
    val needsConfirmation: Boolean,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profileId")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val itemId: Long?,
    val label: String,
    val hour: Int,
    val minute: Int,
    val weekdayMask: Int,
    val enabled: Boolean,
)

@Entity(tableName = "widget_instances")
data class WidgetInstanceEntity(
    @PrimaryKey val appWidgetId: Int,
    val profileMode: String,
    val profileId: Long?,
    val itemIdsCsv: String,
    val palette: String,
    val style: String,
)
