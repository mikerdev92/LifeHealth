package com.health.lifeplus.data

import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.data.local.SessionEntity
import com.health.lifeplus.domain.roundTo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Singleton
class SessionsRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val clock: DeviceClock,
) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun observeActive(profileId: Long): Flow<List<SessionEntity>> =
        database.sessions().observeActive(profileId)

    fun observeNeedsConfirmation(profileId: Long): Flow<List<SessionEntity>> =
        database.sessions().observeNeedsConfirmation(profileId)

    suspend fun activeSession(profileId: Long, itemId: Long): SessionEntity? =
        database.sessions().activeForItem(profileId, itemId)

    suspend fun startSession(profileId: Long, itemId: Long): Result<Long> {
        val item = database.items().get(itemId) ?: return Result.failure(IllegalArgumentException("Item missing"))
        if (item.profileId != profileId || !item.enabled) {
            return Result.failure(IllegalStateException("Item not available"))
        }
        if (database.sessions().activeForItem(profileId, itemId) != null) {
            return Result.failure(IllegalStateException("Session already active"))
        }
        val startMillis = clock.instant().toEpochMilli()
        if (overlapsExisting(profileId, itemId, startMillis, null, excludeSessionId = null)) {
            return Result.failure(IllegalStateException("Session overlaps existing"))
        }
        val id = database.sessions().insert(
            SessionEntity(
                profileId = profileId,
                itemId = itemId,
                startEpochMillis = startMillis,
                endEpochMillis = null,
                timeZone = clock.zone().id,
                estimated = false,
                needsConfirmation = false,
            ),
        )
        return Result.success(id)
    }

    suspend fun stopSession(profileId: Long, itemId: Long): Result<Double> {
        val session = database.sessions().activeForItem(profileId, itemId)
            ?: return Result.failure(IllegalStateException("No active session"))
        return finalizeSession(session, clock.instant().toEpochMilli(), estimated = false, needsConfirmation = false)
    }

    suspend fun applyFallbackClosures() {
        val profiles = database.profiles().observeAll().first()
        val now = clock.instant().toEpochMilli()
        profiles.forEach { profile ->
            database.sessions().allActive(profile.id).forEach { session ->
                val item = database.items().get(session.itemId) ?: return@forEach
                val fallback = item.fallbackMaxMinutes ?: return@forEach
                val elapsedMin = (now - session.startEpochMillis) / 60_000.0
                if (elapsedMin < fallback) return@forEach
                val endMillis = session.startEpochMillis + fallback * 60_000L
                finalizeSession(session, endMillis, estimated = true, needsConfirmation = true)
            }
        }
    }

    suspend fun confirmSession(sessionId: Long, accept: Boolean) {
        val session = database.sessions().get(sessionId) ?: return
        if (!session.needsConfirmation) return
        if (accept) {
            database.sessions().update(session.copy(needsConfirmation = false))
        } else {
            session.endEpochMillis?.let { end ->
                val item = database.items().get(session.itemId) ?: return
                val zone = runCatching { ZoneId.of(session.timeZone) }.getOrDefault(clock.zone())
                val dayKey = LocalDate.ofInstant(Instant.ofEpochMilli(session.startEpochMillis), zone).toString()
                val records = database.records().forItemDay(session.profileId, dayKey, session.itemId)
                records.filter { it.sessionId == sessionId }.forEach { database.records().delete(it.id) }
            }
            database.sessions().update(
                session.copy(
                    endEpochMillis = null,
                    estimated = false,
                    needsConfirmation = false,
                ),
            )
        }
    }

    private suspend fun finalizeSession(
        session: SessionEntity,
        endMillis: Long,
        estimated: Boolean,
        needsConfirmation: Boolean,
    ): Result<Double> {
        if (session.endEpochMillis != null) return Result.failure(IllegalStateException("Already closed"))
        if (overlapsExisting(session.profileId, session.itemId, session.startEpochMillis, endMillis, session.id)) {
            return Result.failure(IllegalStateException("Session overlaps existing"))
        }
        val item = database.items().get(session.itemId)
            ?: return Result.failure(IllegalArgumentException("Item missing"))
        val startMillis = session.startEpochMillis
        val minutes = max(0.0, (endMillis - startMillis) / 60_000.0)
        val rounded = roundTo(minutes, item.decimals)
        val zone = runCatching { ZoneId.of(session.timeZone) }.getOrDefault(clock.zone())
        val startInstant = Instant.ofEpochMilli(startMillis)
        val dayKey = LocalDate.ofInstant(startInstant, zone).toString()
        val timeKey = startInstant.atZone(zone).toLocalTime().format(timeFormat)
        if (rounded > 0.0) {
            database.records().insert(
                RecordEntity(
                    profileId = session.profileId,
                    itemId = session.itemId,
                    localDate = dayKey,
                    localTime = timeKey,
                    timeZone = zone.id,
                    value = rounded,
                    secondValue = null,
                    unitSnapshot = item.unitLabel,
                    source = SOURCE_SESSION,
                    estimated = estimated,
                    note = null,
                    sessionId = session.id,
                ),
            )
        }
        database.sessions().update(
            session.copy(
                endEpochMillis = endMillis,
                estimated = estimated,
                needsConfirmation = needsConfirmation,
            ),
        )
        return Result.success(rounded)
    }

    suspend fun updateSessionTimes(sessionId: Long, startMillis: Long, endMillis: Long?): Result<Unit> {
        val session = database.sessions().get(sessionId) ?: return Result.failure(IllegalArgumentException("Missing"))
        if (overlapsExisting(session.profileId, session.itemId, startMillis, endMillis, sessionId)) {
            return Result.failure(IllegalStateException("Session overlaps existing"))
        }
        database.sessions().update(
            session.copy(startEpochMillis = startMillis, endEpochMillis = endMillis),
        )
        return Result.success(Unit)
    }

    private suspend fun overlapsExisting(
        profileId: Long,
        itemId: Long,
        startMillis: Long,
        endMillis: Long?,
        excludeSessionId: Long?,
    ): Boolean {
        val proposedEnd = endMillis ?: Long.MAX_VALUE
        return database.sessions().allForItem(profileId, itemId).any { other ->
            if (other.id == excludeSessionId) return@any false
            val otherEnd = other.endEpochMillis ?: Long.MAX_VALUE
            startMillis < otherEnd && other.startEpochMillis < proposedEnd
        }
    }

    private companion object {
        const val SOURCE_SESSION = "session"
    }
}