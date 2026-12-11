package com.health.lifeplus.data

import androidx.room.withTransaction
import com.health.lifeplus.data.local.HabitNoteEntity
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.domain.DashItem
import com.health.lifeplus.domain.DashNote
import com.health.lifeplus.domain.DashRecord
import com.health.lifeplus.domain.DashboardSnapshot
import com.health.lifeplus.domain.DatedRecord
import com.health.lifeplus.domain.GOAL_EPSILON
import com.health.lifeplus.domain.PeriodBundle
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.buildPeriodStats
import com.health.lifeplus.domain.canApplyDelta
import com.health.lifeplus.domain.dayTotal
import com.health.lifeplus.domain.CatalogItem
import com.health.lifeplus.domain.calculateDailyTargets
import com.health.lifeplus.domain.defaultCatalog
import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import com.health.lifeplus.domain.previousBounds
import com.health.lifeplus.domain.roundTo
import com.health.lifeplus.domain.withPersonalizedGoal
import com.health.lifeplus.domain.withoutCustomGoalMarker
import com.health.lifeplus.domain.withinBounds
import com.health.lifeplus.domain.ProfileMetrics
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import com.health.lifeplus.data.text.refreshOnTextChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

sealed interface WriteUndo {
    data class DeleteRecord(val id: Long) : WriteUndo
    data class RestoreRecord(val record: RecordEntity) : WriteUndo
    data class RevertRecord(val id: Long, val value: Double) : WriteUndo
    data class RevertNote(
        val profileId: Long,
        val localDate: String,
        val previous: HabitNoteEntity?,
    ) : WriteUndo
}

@Singleton
class DashboardRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val clock: DeviceClock,
    private val healthContent: HealthContentRepository,
) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun ensureSeeded(): Long {
        database.profiles().first()?.let { return it.id }
        val profileId = database.profiles().insert(ProfileEntity(name = "Me"))
        database.items().insertAll(defaultCatalog().map { it.toEntity(profileId) })
        return profileId // placeholder; pruned after a real profile is created
    }

    fun observe(profileId: Long, date: LocalDate): Flow<DashboardSnapshot> {
        val key = date.toString()
        return combine(
            database.items().observeEnabled(profileId).refreshOnTextChange(),
            database.records().observeDay(profileId, key),
            database.notes().observe(profileId, key),
        ) { items, records, note ->
            DashboardSnapshot(
                date = date,
                items = items.map { it.toDash() },
                records = records.mapNotNull { it.toDash() },
                note = note?.toDash(),
            )
        }
    }

    fun observeCatalog(profileId: Long): Flow<List<CatalogHabit>> =
        database.items().observeCatalog(profileId).map { items -> items.map { it.toCatalog() } }

    suspend fun setHabitEnabled(profileId: Long, itemId: Long, enabled: Boolean) {
        database.items().setEnabled(profileId, itemId, enabled)
    }

    /** Restores a built-in habit goal/step/icon from the personalized catalog default. */
    suspend fun resetHabitGoalToDefault(profileId: Long, itemId: Long): Boolean {
        val item = database.items().get(itemId) ?: return false
        if (item.profileId != profileId) return false
        val key = item.builtInKey ?: return false
        val profile = database.profiles().get(profileId)
        val metrics = ProfileMetrics(
            gender = profile?.gender,
            birthDate = profile?.birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            heightCm = profile?.heightCm,
            weightKg = profile?.weightKg,
        )
        val targets = calculateDailyTargets(metrics, healthContent.content.value)
        val catalog = defaultCatalog()
            .map { it.withPersonalizedGoal(targets) }
            .firstOrNull { it.builtInKey == key }
            ?: return false
        database.items().update(
            item.copy(
                goal = catalog.goal,
                goalType = catalog.goalType.name,
                step = catalog.step,
                iconKey = catalog.iconKey,
                notes = item.notes.withoutCustomGoalMarker(),
            ),
        )
        return true
    }

    suspend fun defaultCatalogValues(profileId: Long, builtInKey: String): CatalogItem? {
        val profile = database.profiles().get(profileId)
        val metrics = ProfileMetrics(
            gender = profile?.gender,
            birthDate = profile?.birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            heightCm = profile?.heightCm,
            weightKg = profile?.weightKg,
        )
        val targets = calculateDailyTargets(metrics, healthContent.content.value)
        return defaultCatalog()
            .map { it.withPersonalizedGoal(targets) }
            .firstOrNull { it.builtInKey == builtInKey }
    }

    fun observePeriodStats(
        profileId: Long,
        period: StatsPeriod,
        from: LocalDate,
        to: LocalDate,
    ): Flow<PeriodBundle> {
        val (prevFrom, _) = previousBounds(from, to)
        return combine(
            database.items().observeEnabled(profileId).refreshOnTextChange(),
            database.records().observeRange(profileId, prevFrom.toString(), to.toString()),
        ) { items, records ->
            val dated = records.mapNotNull { entity ->
                val date = runCatching { LocalDate.parse(entity.localDate) }.getOrNull() ?: return@mapNotNull null
                DatedRecord(itemId = entity.itemId, date = date, value = entity.value)
            }
            buildPeriodStats(
                items = items.map { it.toDash() },
                records = dated,
                period = period,
                from = from,
                to = to,
            )
        }
    }

    /** Enabled habits for Stats (no records): lets Stats page its cards before loading data. */
    fun observeStatsItems(profileId: Long): Flow<List<DashItem>> =
        database.items().observeEnabled(profileId).refreshOnTextChange().map { list -> list.map { it.toDash() } }

    /**
     * Stats for just [items] (one page of cards) over [from]..[to] plus the previous
     * period used for trends. Long periods stay light: only these habits' values load.
     */
    fun observePeriodStatsFor(
        profileId: Long,
        items: List<DashItem>,
        from: LocalDate,
        to: LocalDate,
    ): Flow<PeriodBundle> {
        if (items.isEmpty()) {
            return kotlinx.coroutines.flow.flowOf(PeriodBundle(StatsPeriod.CUSTOM, from, to, emptyList()))
        }
        val (prevFrom, _) = previousBounds(from, to)
        return database.records()
            .observeStatsValues(profileId, items.map { it.id }, prevFrom.toString(), to.toString())
            .map { rows ->
                val dated = rows.mapNotNull { row ->
                    val date = runCatching { LocalDate.parse(row.localDate) }.getOrNull() ?: return@mapNotNull null
                    DatedRecord(itemId = row.itemId, date = date, value = row.value)
                }
                buildPeriodStats(items, dated, StatsPeriod.CUSTOM, from, to)
            }
            .flowOn(kotlinx.coroutines.Dispatchers.Default)
    }

    fun observeItem(itemId: Long): Flow<DashItem?> =
        database.items().observeById(itemId).refreshOnTextChange().map { it?.toDash() }

    /**
     * One habit's records for the detail analysis. The clock time is kept only where it is the
     * moment the habit happened (manual logs and timed sessions), not for background syncs.
     */
    fun observeItemTimeline(
        profileId: Long,
        itemId: Long,
        from: LocalDate,
        to: LocalDate,
    ): Flow<List<com.health.lifeplus.domain.TimedRecord>> =
        database.records().observeItemRange(profileId, itemId, from.toString(), to.toString())
            .map { rows ->
                rows.mapNotNull { row ->
                    val date = runCatching { LocalDate.parse(row.localDate) }.getOrNull() ?: return@mapNotNull null
                    val timed = row.source == SOURCE_MANUAL || row.source == SessionsRepository.SOURCE_SESSION
                    val time = if (timed) runCatching { java.time.LocalTime.parse(row.localTime) }.getOrNull() else null
                    com.health.lifeplus.domain.TimedRecord(date, time, row.value)
                }
            }
            .flowOn(kotlinx.coroutines.Dispatchers.Default)

    fun observeItemReminders(profileId: Long, itemId: Long): Flow<List<ReminderEntity>> =
        database.reminders().observeForItem(profileId, itemId)

    suspend fun applyStep(profileId: Long, itemId: Long, date: LocalDate, direction: Int): WriteUndo? {
        val item = database.items().get(itemId) ?: return null
        if (item.profileId != profileId || !item.enabled) return null
        val dayKey = date.toString()
        val existing = database.records().forItemDay(profileId, dayKey, itemId)
        val total = dayTotal(existing.map { it.value }, item.aggregation())
        val delta = item.step * direction
        if (!canApplyDelta(total, delta, item.minValue, item.maxValue)) return null
        if (direction < 0) {
            val match = existing.lastOrNull { abs(it.value - item.step) < GOAL_EPSILON }
            if (match != null) {
                database.records().delete(match.id)
                return WriteUndo.RestoreRecord(match)
            }
        }
        val rounded = roundTo(delta, item.decimals)
        if (rounded == 0.0) return null
        val id = database.records().insert(newRecord(profileId, item, dayKey, rounded))
        return WriteUndo.DeleteRecord(id)
    }

    suspend fun logAmount(profileId: Long, itemId: Long, date: LocalDate, amount: Double): WriteUndo? {
        if (!amount.isFinite() || amount < 0.0) return null
        val item = database.items().get(itemId) ?: return null
        if (item.profileId != profileId || !item.enabled) return null
        val rounded = roundTo(amount, item.decimals)
        if (rounded == 0.0 && amount != 0.0) return null
        val dayKey = date.toString()
        val existing = database.records().forItemDay(profileId, dayKey, itemId)
        val total = dayTotal(existing.map { it.value }, item.aggregation())
        if (rounded == 0.0 && total.hasData) return null
        if (!canApplyDelta(total, rounded, item.minValue, item.maxValue)) return null
        val id = database.records().insert(newRecord(profileId, item, dayKey, rounded))
        return WriteUndo.DeleteRecord(id)
    }

    suspend fun updateRecord(recordId: Long, newValue: Double): WriteUndo? {
        if (!newValue.isFinite() || newValue < 0.0) return null
        val record = database.records().get(recordId) ?: return null
        val item = database.items().get(record.itemId) ?: return null
        val rounded = roundTo(newValue, item.decimals)
        if (abs(rounded - record.value) < GOAL_EPSILON) return null
        val existing = database.records().forItemDay(record.profileId, record.localDate, record.itemId)
        val replaced = existing.map { if (it.id == recordId) rounded else it.value }
        val next = dayTotal(replaced, item.aggregation())
        if (!withinBounds(next, item.minValue, item.maxValue)) return null
        database.records().updateValue(recordId, rounded)
        return WriteUndo.RevertRecord(recordId, record.value)
    }

    suspend fun deleteRecord(recordId: Long): WriteUndo? {
        val record = database.records().get(recordId) ?: return null
        val item = database.items().get(record.itemId) ?: return null
        val existing = database.records().forItemDay(record.profileId, record.localDate, record.itemId)
        val remaining = existing.filter { it.id != recordId }.map { it.value }
        val next = dayTotal(remaining, item.aggregation())
        if (!withinBounds(next, item.minValue, item.maxValue)) return null
        database.records().delete(recordId)
        return WriteUndo.RestoreRecord(record)
    }

    suspend fun saveNote(profileId: Long, date: LocalDate, text: String): WriteUndo? {
        val dayKey = date.toString()
        val previous = database.notes().get(profileId, dayKey)
        val trimmed = text.trim()
        if ((previous?.text ?: "") == trimmed) return null
        if (trimmed.isEmpty()) {
            if (previous != null) database.notes().deleteDay(profileId, dayKey)
        } else if (previous == null) {
            database.notes().insert(
                HabitNoteEntity(
                    profileId = profileId,
                    localDate = dayKey,
                    text = trimmed,
                    updatedAtEpochMillis = clock.instant().toEpochMilli(),
                    timeZone = clock.zone().id,
                ),
            )
        } else {
            database.notes().update(
                previous.copy(
                    text = trimmed,
                    updatedAtEpochMillis = clock.instant().toEpochMilli(),
                    timeZone = clock.zone().id,
                ),
            )
        }
        return WriteUndo.RevertNote(profileId, dayKey, previous)
    }

    suspend fun undo(action: WriteUndo) {
        when (action) {
            is WriteUndo.DeleteRecord -> database.records().delete(action.id)
            is WriteUndo.RestoreRecord -> database.records().insert(action.record)
            is WriteUndo.RevertRecord -> database.records().updateValue(action.id, action.value)
            is WriteUndo.RevertNote -> {
                database.notes().deleteDay(action.profileId, action.localDate)
                if (action.previous != null) database.notes().insert(action.previous)
            }
        }
    }

    private fun newRecord(
        profileId: Long,
        item: TrackingItemEntity,
        dayKey: String,
        value: Double,
    ) = RecordEntity(
        profileId = profileId,
        itemId = item.id,
        localDate = dayKey,
        localTime = clock.time().format(timeFormat),
        timeZone = clock.zone().id,
        value = value,
        secondValue = null,
        unitSnapshot = item.unitLabel,
        source = SOURCE_MANUAL,
        estimated = false,
        note = null,
        sessionId = null,
    )

    private fun TrackingItemEntity.aggregation(): Aggregation = Aggregation.valueOf(aggregation)

    private fun TrackingItemEntity.toCatalog() = CatalogHabit(
        id = id,
        builtInKey = builtInKey,
        title = com.health.lifeplus.domain.Labels.habitTitle(builtInKey, title),
        iconKey = iconKey,
        colorKey = colorKey,
        category = category,
        enabled = enabled,
        goal = goal,
        unitLabel = unitLabel,
    )

    private fun TrackingItemEntity.toDash() = DashItem(
        id = id,
        builtInKey = builtInKey,
        title = title,
        iconKey = iconKey,
        colorKey = colorKey,
        category = category,
        aggregation = aggregation(),
        unitLabel = unitLabel,
        step = step,
        goal = goal,
        goalMax = goalMax,
        goalType = GoalType.valueOf(goalType),
        min = minValue,
        max = maxValue,
        decimals = decimals,
        duration = isDuration(),
        grouped = groupedNumbers,
    )

    private fun RecordEntity.toDash(): DashRecord? {
        val parsed = runCatching { LocalTime.parse(localTime, timeFormat) }.getOrNull() ?: return null
        return DashRecord(id = id, itemId = itemId, time = parsed, value = value)
    }

    private fun HabitNoteEntity.toDash(): DashNote {
        val zone = runCatching { ZoneId.of(timeZone) }.getOrDefault(ZoneId.of("UTC"))
        return DashNote(text = text, updatedAt = Instant.ofEpochMilli(updatedAtEpochMillis), zone = zone)
    }

    private companion object {
        const val SOURCE_MANUAL = "manual"
    }
}
