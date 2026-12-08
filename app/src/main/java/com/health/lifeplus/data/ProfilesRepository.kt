package com.health.lifeplus.data

import androidx.room.withTransaction
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.ProfileMetrics
import com.health.lifeplus.domain.calculateDailyTargets
import com.health.lifeplus.domain.defaultCatalog
import com.health.lifeplus.domain.withPersonalizedGoal
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ProfilesRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val preferences: PreferencesRepository,
) {
    fun observeProfiles(): Flow<List<ProfileEntity>> = database.profiles().observeAll()

    val activeProfileId: Flow<Long> = preferences.preferences
        .map { it.activeProfileId }
        .distinctUntilChanged()
        .flatMapLatest { stored ->
            flow { emit(resolveActiveProfileId(stored)) }
        }

    suspend fun pruneRetiredBuiltIns() {
        val keep = defaultCatalog().map { it.builtInKey }
        database.items().deleteBuiltInsExcept(keep)
    }

    /** Insert any missing built-in catalog items for the active profile. */
    suspend fun ensureCatalogItems() {
        val profileId = ensureActiveProfile()
        val existing = database.items().observeCatalog(profileId).first()
        val existingKeys = existing.mapNotNull { it.builtInKey }.toSet()
        val catalog = defaultCatalog()
        val missing = catalog.filter { it.builtInKey !in existingKeys }
        if (missing.isNotEmpty()) {
            database.items().insertAll(missing.map { it.toEntity(profileId) })
        }
        // Keep built-in display titles in sync (e.g. Call minutes → Call time).
        val titles = catalog.associate { it.builtInKey to it.title }
        existing.forEach { item ->
            val key = item.builtInKey ?: return@forEach
            val wanted = titles[key] ?: return@forEach
            if (item.title != wanted) {
                database.items().update(item.copy(title = wanted))
            }
        }
    }

    suspend fun ensureActiveProfile(): Long {
        val stored = preferences.preferences.first().activeProfileId
        return resolveActiveProfileId(stored)
    }

    suspend fun resolveActiveProfileId(stored: Long? = null): Long {
        val prefsId = stored ?: preferences.preferences.first().activeProfileId
        if (prefsId != null && prefsId > 0) {
            database.profiles().get(prefsId)?.let { return prefsId }
        }
        val id = database.withTransaction {
            database.profiles().first()?.id ?: seedDefaultProfileLocked()
        }
        if (prefsId != id) {
            preferences.setActiveProfileId(id)
        }
        return id
    }

    suspend fun createProfile(
        name: String,
        gender: String? = null,
        birthDate: String? = null,
        heightCm: Double? = null,
        weightKg: Double? = null,
        bloodGroup: String? = null,
    ): Long {
        val metrics = ProfileMetrics(
            gender = gender?.trim()?.ifEmpty { null },
            birthDate = birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            heightCm = heightCm,
            weightKg = weightKg,
        )
        val targets = calculateDailyTargets(metrics)
        val profileId = database.withTransaction {
            val newId = database.profiles().insert(
                ProfileEntity(
                    name = name.trim().ifEmpty { "Profile" },
                    gender = metrics.gender,
                    birthDate = birthDate,
                    heightCm = heightCm,
                    weightKg = weightKg,
                    bloodGroup = bloodGroup?.trim()?.ifEmpty { null },
                ),
            )
            database.items().insertAll(
                defaultCatalog()
                    .map { it.withPersonalizedGoal(targets) }
                    .map { it.toEntity(newId) },
            )
            newId
        }
        preferences.setActiveProfileId(profileId)
        return profileId
    }

    suspend fun switchProfile(profileId: Long) {
        checkNotNull(database.profiles().get(profileId)) { "Profile not found" }
        preferences.setActiveProfileId(profileId)
    }

    suspend fun updateProfile(profile: ProfileEntity) {
        database.profiles().update(profile)
    }

    suspend fun deleteProfile(profileId: Long) {
        database.profiles().delete(profileId)
        val remaining = database.profiles().first()
        val nextId = if (remaining != null) {
            remaining.id
        } else {
            database.withTransaction { seedDefaultProfileLocked() }
        }
        preferences.setActiveProfileId(nextId)
    }

    private suspend fun seedDefaultProfileLocked(): Long {
        val profileId = database.profiles().insert(ProfileEntity(name = "Me"))
        database.items().insertAll(defaultCatalog().map { it.toEntity(profileId) })
        return profileId
    }
}