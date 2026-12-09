package com.health.lifeplus.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                profileId INTEGER NOT NULL,
                itemId INTEGER NOT NULL,
                startEpochMillis INTEGER NOT NULL,
                endEpochMillis INTEGER,
                timeZone TEXT NOT NULL,
                estimated INTEGER NOT NULL,
                needsConfirmation INTEGER NOT NULL,
                FOREIGN KEY(profileId) REFERENCES profiles(id) ON DELETE CASCADE,
                FOREIGN KEY(itemId) REFERENCES tracking_items(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_profileId ON sessions(profileId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_itemId ON sessions(itemId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                profileId INTEGER NOT NULL,
                itemId INTEGER,
                label TEXT NOT NULL,
                hour INTEGER NOT NULL,
                minute INTEGER NOT NULL,
                weekdayMask INTEGER NOT NULL,
                enabled INTEGER NOT NULL,
                FOREIGN KEY(profileId) REFERENCES profiles(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_profileId ON reminders(profileId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS widget_instances (
                appWidgetId INTEGER PRIMARY KEY NOT NULL,
                profileMode TEXT NOT NULL,
                profileId INTEGER,
                itemIdsCsv TEXT NOT NULL,
                palette TEXT NOT NULL,
                style TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE profiles ADD COLUMN avatarKey TEXT")
    }
}