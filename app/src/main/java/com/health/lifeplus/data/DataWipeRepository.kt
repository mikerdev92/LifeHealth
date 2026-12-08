package com.health.lifeplus.data

import androidx.room.withTransaction
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.preferences.PreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class DataWipeRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val preferences: PreferencesRepository,
    private val profilesRepository: ProfilesRepository,
) {
    suspend fun deleteActiveProfile() {
        val profileId = profilesRepository.ensureActiveProfile()
        database.profiles().delete(profileId)
        profilesRepository.ensureActiveProfile()
    }

    suspend fun deleteAllData() {
        database.withTransaction {
            database.profiles().observeAll().first().forEach { database.profiles().delete(it.id) }
        }
        preferences.setOnboardingComplete(false)
        preferences.setPinHash(null)
        preferences.setPatternHash(null)
        preferences.setActiveProfileId(profilesRepository.ensureActiveProfile())
    }
}