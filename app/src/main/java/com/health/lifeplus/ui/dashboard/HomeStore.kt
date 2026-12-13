package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.data.RecordChange
import com.health.lifeplus.data.local.DaySignature
import com.health.lifeplus.data.local.HabitNoteEntity
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.domain.DashItem
import com.health.lifeplus.domain.DashNote
import com.health.lifeplus.domain.DashRecord
import com.health.lifeplus.domain.FeatureKind
import com.health.lifeplus.domain.FeatureKinds
import com.health.lifeplus.domain.PresentedEntry
import com.health.lifeplus.domain.PresentedFeature
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.domain.TimedEntry
import com.health.lifeplus.domain.formatNoteStamp
import com.health.lifeplus.domain.mergeTimeline
import com.health.lifeplus.domain.presentFeature
import com.health.lifeplus.domain.presentItem
import com.health.lifeplus.domain.presentItemEntries
import com.health.lifeplus.domain.timelineTimeFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** What Home draws for one day, built off the main thread by [HomeStore]. */
data class HomeData(
    val profileId: Long,
    val date: LocalDate,
    val items: List<PresentedItem>,
    val water: PresentedFeature?,
    val coffee: PresentedFeature?,
    val steps: PresentedFeature?,
    val sleep: PresentedFeature?,
    val timeline: List<PresentedEntry>,
    val noteText: String?,
    val noteStamp: String?,
    val dashItems: Map<Long, DashItem>,
    val records: Map<Long, RecordEntity>,
)

/**
 * Home's single in-memory copy of the active profile's habits and the selected day's records.
 * Loaded once; each change patches the copy and re-presents only the habit it touched, so
 * the other rows keep the same objects and Compose skips them. Not thread-safe: the
 * view model guards every call with one lock and runs them on a worker thread.
 */
internal class HomeStore(
    private val toDashRecord: (RecordEntity) -> DashRecord?,
    private val toDashNote: (HabitNoteEntity) -> DashNote,
) {
    var profileId: Long = NO_PROFILE
        private set
    var date: LocalDate? = null
        private set

    private var items: List<DashItem>? = null
    private var itemsById: Map<Long, DashItem> = emptyMap()
    private var locale: Locale = Locale.getDefault()
    private var timeFormat: DateTimeFormatter = timelineTimeFormat(locale)

    /** Each habit's records for [date], in time order (localTime, id). */
    private val recordsByItem = HashMap<Long, List<RecordEntity>>()
    private val recordsById = HashMap<Long, RecordEntity>()
    private var note: HabitNoteEntity? = null

    private val presented = HashMap<Long, PresentedItem>()
    private val entries = HashMap<Long, List<TimedEntry>>()

    fun reset(profileId: Long) {
        this.profileId = profileId
        date = null
        items = null
        itemsById = emptyMap()
        clearDay()
        note = null
    }

    /** Habits changed (or the app language did): present every row again. */
    fun setItems(list: List<DashItem>, locale: Locale) {
        items = list
        itemsById = list.associateBy { it.id }
        setLocale(locale)
        presentAll()
    }

    /** A new day was loaded from the database. */
    fun setDay(day: LocalDate, records: List<RecordEntity>, note: HabitNoteEntity?) {
        date = day
        this.note = note
        replaceRecords(records)
    }

    /** Someone else (widget, sync, timer) changed the day: take the database's rows. */
    fun replaceRecords(records: List<RecordEntity>) {
        clearDay()
        records.forEach { recordsById[it.id] = it }
        records.groupByTo(HashMap()) { it.itemId }.forEach { (itemId, list) -> recordsByItem[itemId] = list }
        presentAll()
    }

    /** Returns true when the note differs from the one held. */
    fun setNote(value: HabitNoteEntity?): Boolean {
        if (value == note) return false
        note = value
        return true
    }

    fun item(id: Long): DashItem? = itemsById[id]

    fun record(id: Long): RecordEntity? = recordsById[id]

    fun recordsFor(itemId: Long): List<RecordEntity> = recordsByItem[itemId].orEmpty()

    /** Patch one write into the copy; only that habit is presented again. */
    fun apply(change: RecordChange) {
        val itemId = when (change) {
            is RecordChange.Inserted -> {
                val record = change.record
                if (record.localDate != date?.toString() || record.profileId != profileId) return
                recordsById[record.id] = record
                recordsByItem[record.itemId] = (recordsFor(record.itemId) + record)
                    .sortedWith(compareBy<RecordEntity> { it.localTime }.thenBy { it.id })
                record.itemId
            }
            is RecordChange.Deleted -> {
                val record = recordsById.remove(change.id) ?: return
                recordsByItem[record.itemId] = recordsFor(record.itemId).filter { it.id != change.id }
                record.itemId
            }
            is RecordChange.ValueChanged -> {
                val record = recordsById[change.id] ?: return
                val updated = record.copy(value = change.value)
                recordsById[change.id] = updated
                recordsByItem[record.itemId] = recordsFor(record.itemId).map { if (it.id == change.id) updated else it }
                record.itemId
            }
        }
        presentOne(itemId)
    }

    /** Does the database's fingerprint of the day match this copy? */
    fun matches(signature: DaySignature): Boolean {
        val all = recordsById.values
        if (all.size != signature.count) return false
        if ((all.maxOfOrNull { it.id } ?: 0L) != signature.maxId) return false
        if (all.sumOf { it.id } != signature.idSum) return false
        return abs(all.sumOf { it.value } - signature.valueSum) < SIGNATURE_EPSILON
    }

    /** Current Home picture, or null until the habits and the day are both loaded. */
    fun snapshot(): HomeData? {
        val list = items ?: return null
        val day = date ?: return null
        val rows = list.mapNotNull { presented[it.id] }
        val byKey = rows.associateBy { it.builtInKey }
        fun feature(key: String): PresentedFeature? {
            val row = byKey[key] ?: return null
            val item = itemsById[row.id] ?: return null
            val kind: FeatureKind = FeatureKinds.getValue(key)
            return presentFeature(row, item, recordsFor(item.id).map { it.value }, locale, kind)
        }
        val held = note?.let(toDashNote)
        return HomeData(
            profileId = profileId,
            date = day,
            items = rows,
            water = feature("water"),
            coffee = feature("coffee"),
            steps = feature("steps"),
            sleep = feature("sleep"),
            timeline = mergeTimeline(list.flatMap { entries[it.id].orEmpty() }),
            noteText = held?.text?.takeIf { it.isNotBlank() },
            noteStamp = held?.let { formatNoteStamp(it, locale) },
            dashItems = itemsById,
            records = HashMap(recordsById),
        )
    }

    private fun setLocale(value: Locale) {
        if (value == locale) return
        locale = value
        timeFormat = timelineTimeFormat(value)
    }

    private fun clearDay() {
        recordsByItem.clear()
        recordsById.clear()
        presented.clear()
        entries.clear()
    }

    private fun presentAll() {
        presented.clear()
        entries.clear()
        items?.forEach { presentOne(it.id) }
    }

    private fun presentOne(itemId: Long) {
        val item = itemsById[itemId] ?: return
        val records = recordsFor(itemId)
        presented[itemId] = presentItem(item, records.map { it.value }, locale)
        entries[itemId] = presentItemEntries(item, records.mapNotNull(toDashRecord), timeFormat, locale)
    }

    private companion object {
        const val NO_PROFILE = -1L
        const val SIGNATURE_EPSILON = 1e-6
    }
}
