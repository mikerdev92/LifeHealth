package com.health.lifeplus.data

import com.health.lifeplus.data.local.DaySignature
import com.health.lifeplus.data.local.HabitNoteEntity
import com.health.lifeplus.data.local.LifePlusDatabase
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

/** What one write did to a day's records, so an in-memory copy can follow without reloading. */
sealed interface RecordChange {
    data class Inserted(val record: RecordEntity) : RecordChange
    data class Deleted(val id: Long) : RecordChange
    data class ValueChanged(val id: Long, val value: Double) : RecordChange
}

data class RecordWrite(val undo: WriteUndo, val change: RecordChange)

@Singleton
class DashboardRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val clock: DeviceClock,
    private val healthContent: HealthContentRepository,
) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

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

    /**
     * Several periods from ONE read: the habits and the records of the window covering all
     * of them (with each one's previous period) are read once, then each bundle is built.
     */
    fun observePeriodStatsMany(
        profileId: Long,
        periods: List<Triple<StatsPeriod, LocalDate, LocalDate>>,
    ): Flow<List<PeriodBundle>> {
        val start = periods.minOf { previousBounds(it.second, it.third).first }
        val end = periods.maxOf { it.third }
        return combine(
            database.items().observeEnabled(profileId).refreshOnTextChange(),
            database.records().observeRange(profileId, start.toString(), end.toString()),
        ) { items, records ->
            val dash = items.map { it.toDash() }
            val dated = records.mapNotNull { entity ->
                val date = runCatching { LocalDate.parse(entity.localDate) }.getOrNull() ?: return@mapNotNull null
                DatedRecord(itemId = entity.itemId, date = date, value = entity.value)
            }
            periods.map { (period, from, to) -> buildPeriodStats(dash, dated, period, from, to) }
        }.flowOn(kotlinx.coroutines.Dispatchers.Default)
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
        val existing = database.records().forItemDay(profileId, date.toString(), itemId)
        return applyStep(profileId, item.toDash(), date, existing, direction)?.undo
    }

    /**
     * +/- on [item] given its [existing] records for [date] (Home passes its in-memory copy,
     * so nothing is read back). Returns what changed so the caller can patch its cache.
     */
    suspend fun applyStep(
        profileId: Long,
        item: DashItem,
        date: LocalDate,
        existing: List<RecordEntity>,
        direction: Int,
    ): RecordWrite? {
        val total = dayTotal(existing.map { it.value }, item.aggregation)
        val delta = item.step * direction
        if (!canApplyDelta(total, delta, item.min, item.max)) return null
        if (direction < 0) {
            val match = existing.lastOrNull { abs(it.value - item.step) < GOAL_EPSILON }
            if (match != null) {
                database.records().delete(match.id)
                return RecordWrite(WriteUndo.RestoreRecord(match), RecordChange.Deleted(match.id))
            }
        }
        val rounded = roundTo(delta, item.decimals)
        if (rounded == 0.0) return null
        return insert(newRecord(profileId, item, date.toString(), rounded))
    }

    suspend fun logAmount(
        profileId: Long,
        item: DashItem,
        date: LocalDate,
        existing: List<RecordEntity>,
        amount: Double,
    ): RecordWrite? {
        if (!amount.isFinite() || amount < 0.0) return null
        val rounded = roundTo(amount, item.decimals)
        if (rounded == 0.0 && amount != 0.0) return null
        val total = dayTotal(existing.map { it.value }, item.aggregation)
        if (rounded == 0.0 && total.hasData) return null
        if (!canApplyDelta(total, rounded, item.min, item.max)) return null
        return insert(newRecord(profileId, item, date.toString(), rounded))
    }

    /** [existing] is the record's habit's records for that day, [record] among them. */
    suspend fun updateRecord(
        record: RecordEntity,
        item: DashItem,
        existing: List<RecordEntity>,
        newValue: Double,
    ): RecordWrite? {
        if (!newValue.isFinite() || newValue < 0.0) return null
        val rounded = roundTo(newValue, item.decimals)
        if (abs(rounded - record.value) < GOAL_EPSILON) return null
        val replaced = existing.map { if (it.id == record.id) rounded else it.value }
        val next = dayTotal(replaced, item.aggregation)
        if (!withinBounds(next, item.min, item.max)) return null
        database.records().updateValue(record.id, rounded)
        return RecordWrite(
            WriteUndo.RevertRecord(record.id, record.value),
            RecordChange.ValueChanged(record.id, rounded),
        )
    }

    suspend fun deleteRecord(
        record: RecordEntity,
        item: DashItem,
        existing: List<RecordEntity>,
    ): RecordWrite? {
        val remaining = existing.filter { it.id != record.id }.map { it.value }
        val next = dayTotal(remaining, item.aggregation)
        if (!withinBounds(next, item.min, item.max)) return null
        database.records().delete(record.id)
        return RecordWrite(WriteUndo.RestoreRecord(record), RecordChange.Deleted(record.id))
    }

    suspend fun dayRecords(profileId: Long, date: LocalDate): List<RecordEntity> =
        database.records().forDay(profileId, date.toString())

    suspend fun dayNote(profileId: Long, date: LocalDate): HabitNoteEntity? =
        database.notes().get(profileId, date.toString())

    fun observeDayNote(profileId: Long, date: LocalDate): Flow<HabitNoteEntity?> =
        database.notes().observe(profileId, date.toString())

    fun observeDaySignature(profileId: Long, date: LocalDate): Flow<DaySignature> =
        database.records().observeDaySignature(profileId, date.toString())

    suspend fun daySignature(profileId: Long, date: LocalDate): DaySignature =
        database.records().daySignature(profileId, date.toString())

    /** The dashboard model of a stored habit (the widget keeps the entities it read once). */
    fun dashItem(entity: TrackingItemEntity): DashItem = entity.toDash()

    /** Every enabled habit plus all records in [from]..[to], as one query each (Insights). */
    fun observeItemsAndRange(profileId: Long, from: LocalDate, to: LocalDate): Flow<Pair<List<DashItem>, List<DatedRecord>>> =
        combine(
            database.items().observeEnabled(profileId).refreshOnTextChange(),
            database.records().observeRange(profileId, from.toString(), to.toString()),
        ) { items, records ->
            items.map { it.toDash() } to records.mapNotNull { entity ->
                val date = runCatching { LocalDate.parse(entity.localDate) }.getOrNull() ?: return@mapNotNull null
                DatedRecord(itemId = entity.itemId, date = date, value = entity.value)
            }
        }

    /** Home's view of a stored record (null if its time cannot be read). */
    fun dashRecord(record: RecordEntity): DashRecord? = record.toDash()

    fun dashNote(note: HabitNoteEntity): DashNote = note.toDash()

    private suspend fun insert(record: RecordEntity): RecordWrite {
        val id = database.records().insert(record)
        return RecordWrite(WriteUndo.DeleteRecord(id), RecordChange.Inserted(record.copy(id = id)))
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

    /** Reverts [action]; returns the record change (null for notes) so caches can patch it. */
    suspend fun undo(action: WriteUndo): RecordChange? = when (action) {
        is WriteUndo.DeleteRecord -> {
            database.records().delete(action.id)
            RecordChange.Deleted(action.id)
        }
        is WriteUndo.RestoreRecord -> {
            val id = database.records().insert(action.record)
            RecordChange.Inserted(action.record.copy(id = id))
        }
        is WriteUndo.RevertRecord -> {
            database.records().updateValue(action.id, action.value)
            RecordChange.ValueChanged(action.id, action.value)
        }
        is WriteUndo.RevertNote -> {
            database.notes().deleteDay(action.profileId, action.localDate)
            if (action.previous != null) database.notes().insert(action.previous)
            null
        }
    }

    private fun newRecord(
        profileId: Long,
        item: DashItem,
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
