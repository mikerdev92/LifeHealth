package com.health.lifeplus.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        TrackingItemEntity::class,
        RecordEntity::class,
        HabitNoteEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LifePlusDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun items(): TrackingItemDao
    abstract fun records(): RecordDao
    abstract fun notes(): HabitNoteDao
}
