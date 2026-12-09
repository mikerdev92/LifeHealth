package com.health.lifeplus.data

import androidx.room.withTransaction
import com.health.lifeplus.data.local.LifePlusDatabase
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataWipeRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val profilesRepository: ProfilesRepository,
) {
    suspend fun clearActiveProfileData() {
        val profileId = profilesRepository.ensureActiveProfile()
        clearProfileData(profileId)
    }

    suspend fun clearAllProfilesData() {
        val ids = database.profiles().allIds()
        database.withTransaction {
            ids.forEach { clearProfileDataLocked(it) }
        }
    }

    private suspend fun clearProfileData(profileId: Long) {
        database.withTransaction { clearProfileDataLocked(profileId) }
    }

    private suspend fun clearProfileDataLocked(profileId: Long) {
        database.records().deleteForProfile(profileId)
        database.sessions().deleteForProfile(profileId)
        database.notes().deleteForProfile(profileId)
        database.reminders().deleteForProfile(profileId)
    }
}
