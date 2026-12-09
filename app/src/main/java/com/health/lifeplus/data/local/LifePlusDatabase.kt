package com.health.lifeplus.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        TrackingItemEntity::class,
        RecordEntity::class,
        HabitNoteEntity::class,
        SessionEntity::class,
        ReminderEntity::class,
        WidgetInstanceEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class LifePlusDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun items(): TrackingItemDao
    abstract fun records(): RecordDao
    abstract fun notes(): HabitNoteDao
    abstract fun sessions(): SessionDao
    abstract fun reminders(): ReminderDao
    abstract fun widgetInstances(): WidgetInstanceDao
}
