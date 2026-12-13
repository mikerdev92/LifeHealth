package com.health.lifeplus.domain

import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

data class DashItem(
    val id: Long,
    val builtInKey: String?,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val category: String,
    val aggregation: Aggregation,
    val unitLabel: String,
    val step: Double,
    val goal: Double?,
    val goalMax: Double?,
    val goalType: GoalType,
    val min: Double,
    val max: Double?,
    val decimals: Int,
    val duration: Boolean,
    val grouped: Boolean,
)

data class DashRecord(
    val id: Long,
    val itemId: Long,
    val time: LocalTime,
    val value: Double,
)

data class DashNote(
    val text: String,
    val updatedAt: Instant,
    val zone: ZoneId,
)

data class DashboardSnapshot(
    val date: LocalDate,
    val items: List<DashItem>,
    val records: List<DashRecord>,
    val note: DashNote?,
)

data class PresentedItem(
    val id: Long,
    val builtInKey: String?,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val category: String,
    val hasData: Boolean,
    val valueText: String?,
    val hasGoal: Boolean,
    val barFraction: Float,
    val percent: Int?,
    val aboveGoal: Boolean,
    val met: Boolean?,
    val canDecrease: Boolean,
    val canIncrease: Boolean,
    val stepText: String,
    val decimals: Int,
    val unitLabel: String,
    val total: Double,
    val goalValue: Double?,
    val duration: Boolean,
    val grouped: Boolean,
    val autoTracked: Boolean = false,
    val sessionActive: Boolean = false,
)

data class PresentedFeature(
    val hasData: Boolean,
    val primaryText: String?,
    val goalText: String?,
    val percent: Int?,
    val met: Boolean?,
    val aboveGoal: Boolean,
    val barFraction: Float,
    val total: Double,
    val duration: Boolean,
    val grouped: Boolean,
    val decimals: Int,
    val unitLabel: String,
    val goalValue: Double?,
)

data class PresentedEntry(
    val id: Long,
    val itemId: Long,
    val iconKey: String,
    val colorKey: String,
    val timeText: String,
    val headline: String,
    val detail: String,
    val value: Double,
)

data class TodayPresentation(
    val items: List<PresentedItem>,
    val water: PresentedFeature?,
    val coffee: PresentedFeature?,
    val steps: PresentedFeature?,
    val sleep: PresentedFeature?,
    val timeline: List<PresentedEntry>,
    val noteText: String?,
    val noteStamp: String?,
)

fun presentToday(snapshot: DashboardSnapshot, locale: Locale): TodayPresentation {
    val recordsByItem = snapshot.records.groupBy { it.itemId }
    val items = snapshot.items.map { item ->
        presentItem(item, recordsByItem[item.id].orEmpty().map { it.value }, locale)
    }
    val byKey = items.associateBy { it.builtInKey }
    val dashById = snapshot.items.associateBy { it.id }
    fun feature(key: String, kind: FeatureKind): PresentedFeature? {
        val presented = byKey[key] ?: return null
        val item = dashById[presented.id] ?: return null
        return presentFeature(presented, item, recordsByItem[item.id].orEmpty().map { it.value }, locale, kind)
    }
    return TodayPresentation(
        items = items,
        water = feature("water", FeatureKind.VALUE),
        coffee = feature("coffee", FeatureKind.VALUE),
        steps = feature("steps", FeatureKind.COUNT),
        sleep = feature("sleep", FeatureKind.DURATION),
        timeline = presentTimeline(snapshot, locale),
        noteText = snapshot.note?.text?.takeIf { it.isNotBlank() },
        noteStamp = snapshot.note?.let { formatNoteStamp(it, locale) },
    )
}

enum class FeatureKind { VALUE, COUNT, DURATION }

/** Built-in habits shown as feature cards on Home, and how each is formatted. */
val FeatureKinds: Map<String, FeatureKind> = mapOf(
    "water" to FeatureKind.VALUE,
    "coffee" to FeatureKind.VALUE,
    "steps" to FeatureKind.COUNT,
    "sleep" to FeatureKind.DURATION,
)

fun presentFeature(
    presented: PresentedItem,
    item: DashItem,
    values: List<Double>,
    locale: Locale,
    kind: FeatureKind,
): PresentedFeature {
    val total = dayTotal(values, item.aggregation)
    val primary = if (!total.hasData) {
        null
    } else {
        when (kind) {
            FeatureKind.VALUE -> formatValueLine(item, total, locale)
            FeatureKind.COUNT -> formatGrouped(total.total, locale)
            FeatureKind.DURATION -> formatMinutes(total.total)
        }
    }
    val goalText = item.goal?.let { goal ->
        when (kind) {
            FeatureKind.COUNT -> formatGrouped(goal, locale)
            FeatureKind.DURATION -> formatMinutes(goal)
            FeatureKind.VALUE -> null
        }
    }
    return PresentedFeature(
        hasData = total.hasData,
        primaryText = primary,
        goalText = goalText,
        percent = presented.percent,
        met = presented.met,
        aboveGoal = presented.aboveGoal,
        barFraction = presented.barFraction,
        total = if (total.hasData) total.total else 0.0,
        duration = item.duration,
        grouped = item.grouped,
        decimals = item.decimals,
        unitLabel = item.unitLabel,
        goalValue = item.goal,
    )
}

fun presentItem(item: DashItem, values: List<Double>, locale: Locale): PresentedItem {
    val total = dayTotal(values, item.aggregation)
    val spec = GoalSpec(item.goalType, item.goal, item.goalMax)
    val goal = goalSnapshot(total, spec)
    val hasGoal = item.goalType != GoalType.NONE && item.goal != null
    val percent = if (hasGoal && total.hasData && goal.fraction != null) {
        round(goal.fraction * 100.0).toInt()
    } else {
        null
    }
    val bar = if (!hasGoal || !total.hasData || goal.fraction == null) {
        0f
    } else {
        goal.fraction.coerceIn(0.0, 1.0).toFloat()
    }
    val auto = item.builtInKey in AutoTrackedBuiltIns
    return PresentedItem(
        id = item.id,
        builtInKey = item.builtInKey,
        title = item.title,
        iconKey = item.iconKey,
        colorKey = item.colorKey,
        category = item.category,
        hasData = total.hasData,
        valueText = formatValueLine(item, total, locale),
        hasGoal = hasGoal,
        barFraction = bar,
        percent = percent,
        aboveGoal = goal.aboveGoal,
        met = if (total.hasData) goal.met else null,
        canDecrease = !auto && canApplyDelta(total, -item.step, item.min, item.max),
        canIncrease = !auto && canApplyDelta(total, item.step, item.min, item.max),
        stepText = formatMagnitude(item.step, item, locale),
        decimals = item.decimals,
        unitLabel = item.unitLabel,
        total = if (total.hasData) total.total else 0.0,
        goalValue = item.goal,
        duration = item.duration,
        grouped = item.grouped,
        autoTracked = auto,
    )
}

/**
 * Built-ins filled only from device logs — not manual +/- or timers.
 * Steps stay adjustable so they can be logged by hand; sensor sync still adds its own record.
 */
val AutoTrackedBuiltIns = setOf(
    "calls",
    "call_minutes",
    "messages",
    "screen",
)

private fun presentTimeline(snapshot: DashboardSnapshot, locale: Locale): List<PresentedEntry> {
    val items = snapshot.items.associateBy { it.id }
    val timeFormat = timelineTimeFormat(locale)
    val byItem = snapshot.records.groupBy { it.itemId }
    val entries = byItem.flatMap { (itemId, records) ->
        val item = items[itemId] ?: return@flatMap emptyList()
        presentItemEntries(item, records, timeFormat, locale)
    }
    return mergeTimeline(entries)
}

fun timelineTimeFormat(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", locale)

/** One timeline row with the moment it sorts by. */
data class TimedEntry(val time: LocalTime, val entry: PresentedEntry)

/** Timeline rows for one habit's day [records] (in time order), each with its running total. */
fun presentItemEntries(
    item: DashItem,
    records: List<DashRecord>,
    timeFormat: DateTimeFormatter,
    locale: Locale,
): List<TimedEntry> {
    val values = ArrayList<Double>(records.size)
    return records.map { record ->
        values += record.value
        val total = dayTotal(values.toList(), item.aggregation)
        TimedEntry(
            time = record.time,
            entry = PresentedEntry(
                id = record.id,
                itemId = item.id,
                iconKey = item.iconKey,
                colorKey = item.colorKey,
                timeText = record.time.format(timeFormat),
                headline = entryHeadline(item, record.value, locale),
                detail = formatValueLine(item, total, locale).orEmpty(),
                value = record.value,
            ),
        )
    }
}

/** All habits' rows, newest first (same order as records sorted by time then id, reversed). */
fun mergeTimeline(entries: List<TimedEntry>): List<PresentedEntry> =
    entries.sortedWith(compareByDescending<TimedEntry> { it.time }.thenByDescending { it.entry.id })
        .map { it.entry }

internal fun formatValueLine(item: DashItem, total: DayTotal, locale: Locale): String? {
    if (!total.hasData) return null
    return formatLiveLine(
        shown = total.total,
        goal = item.goal,
        hasGoal = item.goalType != GoalType.NONE && item.goal != null,
        duration = item.duration,
        grouped = item.grouped,
        decimals = item.decimals,
        unitLabel = item.unitLabel,
        locale = locale,
    )
}

fun formatLiveLine(
    shown: Double,
    goal: Double?,
    hasGoal: Boolean,
    duration: Boolean,
    grouped: Boolean,
    decimals: Int,
    unitLabel: String,
    locale: Locale,
): String {
    val goalValue = if (hasGoal) goal else null
    if (duration) return formatDurationAmount(shown, goalValue, locale)
    val current = if (grouped) formatGrouped(shown, locale) else formatPlain(shown, decimals, locale)
    if (goalValue == null) return current + amountSuffix(duration = false, grouped = grouped, unitLabel = unitLabel)
    val goalText = if (grouped) formatGrouped(goalValue, locale) else formatPlain(goalValue, decimals, locale)
    return "$current / $goalText${amountSuffix(false, grouped, unitLabel)}"
}

private fun formatDurationAmount(value: Double, goalMinutes: Double?, locale: Locale): String {
    val short = value < 60.0 && (goalMinutes == null || goalMinutes < 60.0)
    if (short) {
        val current = formatPlain(value, 0, locale)
        val min = Labels.unit("min", 2.0)
        if (goalMinutes == null) return "$current $min"
        return "$current / ${formatPlain(goalMinutes, 0, locale)} $min"
    }
    val current = formatMinutes(value)
    if (goalMinutes == null) return current
    return "$current / ${formatMinutes(goalMinutes)}"
}

private fun amountSuffix(duration: Boolean, grouped: Boolean, unitLabel: String): String {
    if (duration || grouped) return ""
    if (unitLabel.isBlank() || unitLabel == "times") return ""
    return " " + Labels.unit(unitLabel, 2.0)
}

internal fun entryHeadline(item: DashItem, value: Double, locale: Locale): String {
    val sign = if (value < 0) "\u2212" else "+"
    val magnitude = formatMagnitude(abs(value), item, locale)
    if (item.grouped) return sign + magnitude
    val name = item.title.lowercase(locale)
    return "$sign$magnitude $name"
}

fun formatMagnitude(value: Double, item: DashItem, locale: Locale): String {
    if (item.duration) return formatMinutes(value)
    if (item.grouped) {
        return formatGrouped(value, locale) + " " + pluralUnit(value, item.unitLabel)
    }
    val number = formatPlain(value, item.decimals, locale)
    if (item.unitLabel.isBlank() || item.unitLabel == "times") return number
    return "$number ${pluralUnit(value, item.unitLabel)}"
}

private fun pluralUnit(value: Double, unit: String): String = Labels.unit(unit, value)

fun formatNoteStamp(note: DashNote, locale: Locale): String {
    val zoned = note.updatedAt.atZone(note.zone)
    return DateTimeFormatter.ofPattern("MMM d, h:mm a", locale).format(zoned)
}
