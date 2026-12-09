package com.health.lifeplus.data

import android.content.Context
import androidx.room.Room
import com.health.lifeplus.data.local.LifePlusDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): LifePlusDatabase {
        return Room.databaseBuilder(context, LifePlusDatabase::class.java, "lifeplus.db")
            .addMigrations(
                com.health.lifeplus.data.local.MIGRATION_1_2,
                com.health.lifeplus.data.local.MIGRATION_2_3,
            )
            .build()
    }
}
