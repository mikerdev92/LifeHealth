package com.health.lifeplus.widget

import android.content.Context
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.WidgetInstanceEntity
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.AutoTrackedBuiltIns
import com.health.lifeplus.domain.GoalSpec
import com.health.lifeplus.domain.canApplyDelta
import com.health.lifeplus.domain.dayTotal
import com.health.lifeplus.domain.formatLiveLine
import com.health.lifeplus.domain.goalSnapshot
import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import com.health.lifeplus.domain.model.ItemType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.room.InvalidationTracker
import com.health.lifeplus.data.RecordChange
import com.health.lifeplus.data.local.DaySignature
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.data.local.TrackingItemEntity

data class WidgetItemLine(
    val itemId: Long,
    val title: String,
    val iconKey: String,
    val category: String,
    val colorKey: String,
    val totalText: String,
    val goalText: String?,
    val percent: Int?,
    val hasData: Boolean,
    val hasGoal: Boolean,
    val barFraction: Float,
    val aboveGoal: Boolean,
    val step: Double,
    val canAdjust: Boolean,
    val canDecrease: Boolean,
    val canIncrease: Boolean,
    /** Goal met today (null when there is no goal or no data). */
    val met: Boolean? = null,
    /**
     * Fill the ring's travelling light is sized for. Equal to [barFraction], except while a
     * − / + ease runs: then it stays at the final value so the light restarts only once.
     */
    val shineFraction: Float = barFraction,
)

data class WidgetRenderState(
    val locked: Boolean,
    val lines: List<WidgetItemLine>,
    val layoutSize: WidgetLayoutSize,
    val style: WidgetSurfaceStyle,
    val opacityPercent: Int,
    val environment: AppEnvironment,
    val showProgress: Boolean,
    val showDate: Boolean,
    val showActions: Boolean,
    val emergencyEnabled: Boolean = false,
    val emergencyNumbers: List<String> = emptyList(),
    /** Living background effect (the profile's choice, Auto resolved for this widget's scene). */
    val ambientEffect: com.health.lifeplus.data.preferences.AmbientEffect =
        com.health.lifeplus.data.preferences.AmbientEffect.OFF,
    /** Device-wide Low / Medium / High effects level (same as the app). */
    val effects: com.health.lifeplus.domain.EffectsLevel = com.health.lifeplus.domain.EffectsLevel.HIGH,
    val dateLabel: String,
    val timeLabel: String,
    val progressPhase: Float = 0f,
    val tickEpochMs: Long = 0L,
    val pageIndex: Int = 0,
    val pageCount: Int = 1,
    /**
     * One sliding line: what to do (or not do) today, from the Insights rules. Shown locked
     * and unlocked; while locked it names habits only, never an amount.
     */
    val tip: String = "",
)

@Singleton
class WidgetRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: LifePlusDatabase,
    private val profilesRepository: ProfilesRepository,
    private val dashboardRepository: DashboardRepository,
    private val preferences: PreferencesRepository,
    private val clock: DeviceClock,
    private val deviceProfiler: com.health.lifeplus.data.DeviceProfiler,
    private val healthContent: com.health.lifeplus.data.HealthContentRepository,
) {
    suspend fun activeProfileId(): Long = profilesRepository.ensureActiveProfile()

    suspend fun isWidgetLocked(): Boolean {
        val prefs = preferences.preferences.first()
        return !prefs.widgetUnlocked()
    }

    /**
     * The profile whose data and design a widget shows: its fixed profile when the widget is
     * pinned to one that still exists, otherwise the active profile.
     */
    private suspend fun widgetProfileId(binding: WidgetInstanceEntity?): Long {
        val fixed = binding?.toConfig()?.takeIf { it.profileMode == "fixed" }?.profileId
        if (fixed != null && database.profiles().get(fixed) != null) return fixed
        return activeProfileId()
    }

    /** Widget design saved for one profile (items, theme, style, switches, emergency numbers). */
    suspend fun loadProfileConfig(profileId: Long): WidgetConfig {
        val dao = database.widgetInstances()
        val stored = dao.get(profileTemplateId(profileId))
            // First open after the per-profile update: start from the old shared design.
            ?: dao.get(WIDGET_DESIGNER_TEMPLATE_ID)
        return (stored?.toConfig() ?: WidgetConfig()).copy(profileMode = "active", profileId = null)
    }

    /** Designer draft for [profileId], including how placed widgets pick their profile. */
    suspend fun loadDesignerConfig(profileId: Long): WidgetConfig {
        val design = loadProfileConfig(profileId)
        val binding = placedBindings().firstOrNull()?.toConfig()
        return if (binding?.profileMode == "fixed" && binding.profileId != null) {
            design.copy(profileMode = "fixed", profileId = binding.profileId)
        } else {
            design
        }
    }

    /** Effective config a placed widget renders with: its profile's design plus its binding. */
    suspend fun loadConfig(appWidgetId: Int): WidgetConfig {
        val binding = database.widgetInstances().get(appWidgetId)?.takeIf { appWidgetId >= 0 }
        val profileId = widgetProfileId(binding)
        val design = loadProfileConfig(profileId)
        val bound = binding?.toConfig()
        return if (bound?.profileMode == "fixed" && bound.profileId == profileId) {
            design.copy(profileMode = "fixed", profileId = profileId)
        } else {
            design
        }
    }

    suspend fun saveDesignerConfig(profileId: Long, config: WidgetConfig) {
        val dao = database.widgetInstances()
        dao.upsert(config.copy(profileMode = "active", profileId = null).toEntity(profileTemplateId(profileId)))
        // Placed widgets keep only their binding; the design itself stays with the profile.
        val binding = if (config.profileMode == "fixed") {
            WidgetConfig(profileMode = "fixed", profileId = config.profileId ?: profileId)
        } else {
            WidgetConfig()
        }
        placedBindings().forEach { entity ->
            dao.upsert(binding.toEntity(entity.appWidgetId))
        }
        refreshLifePlusWidgets(context)
        runCatching { WidgetPickerPreview.publish(context) }
    }

    private suspend fun placedBindings(): List<WidgetInstanceEntity> =
        database.widgetInstances().all().filter { it.appWidgetId >= 0 }

    suspend fun provisionInstanceForWidget(appWidgetId: Int) {
        if (database.widgetInstances().get(appWidgetId) != null) return
        // New widgets follow the same profile rule as the ones already placed.
        val binding = placedBindings().firstOrNull()?.toConfig()
            ?.takeIf { it.profileMode == "fixed" && it.profileId != null }
            ?.let { WidgetConfig(profileMode = "fixed", profileId = it.profileId) }
            ?: WidgetConfig()
        database.widgetInstances().upsert(binding.toEntity(appWidgetId))
    }

    suspend fun deleteInstance(appWidgetId: Int) {
        if (appWidgetId == WIDGET_DESIGNER_TEMPLATE_ID) return
        database.widgetInstances().delete(appWidgetId)
    }

    /**
     * [preview]: the picture for the launcher's add/pin dialog, made while the app is open
     * and unlocked, so it shows the habits even when the home widget's privacy lock is on.
     */
    suspend fun renderState(appWidgetId: Int, preview: Boolean = false): WidgetRenderState {
        val locked = !preview && isWidgetLocked()
        val binding = database.widgetInstances().get(appWidgetId)?.takeIf { appWidgetId >= 0 }
        val profileId = widgetProfileId(binding)
        val config = loadConfig(appWidgetId)
        // All selected items; the widget shows as many as its height fits (rows never shrink).
        // Lines and tip come from the same cached day: no per-habit queries.
        val (lines, tip) = dayLock.withLock {
            val cache = dayFor(profileId)
            val rows = if (locked) emptyList() else linesFrom(cache, config.itemIds, MAX_WIDGET_LINES)
            rows to runCatching { tipFrom(cache, private = locked) }.getOrDefault("")
        }
        // 4×4 page shown when the habits do not all fit (clamped to the drawn size's pages).
        val pageIndex = if (appWidgetId >= 0) WidgetPages.get(context, appWidgetId) else 0
        val pageCount = 1
        val now = java.time.LocalTime.now()
        val dateLabel = clock.today().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
        val timeLabel = now.format(DateTimeFormatter.ofPattern("h:mm:ss a", Locale.getDefault()))
        val nowMs = System.currentTimeMillis()
        val phase = ((nowMs % 2_600L) / 2_600f).coerceIn(0f, 1f)
        val environment = storedWidgetEnvironment(config.palette)
        val profilePrefs = preferences.preferencesForProfile(profileId)
        val effects = deviceProfiler.effectiveLevel(profilePrefs.effectsLevel)
        // The living background runs only on High, as in the app.
        val ambient = if (effects == com.health.lifeplus.domain.EffectsLevel.HIGH) profilePrefs.ambientEffect.resolve(environment)
        else com.health.lifeplus.data.preferences.AmbientEffect.OFF
        return WidgetRenderState(
            locked = locked,
            lines = lines,
            layoutSize = config.layoutSize,
            style = config.style,
            opacityPercent = config.opacityPercent,
            environment = environment,
            ambientEffect = ambient,
            effects = effects,
            showProgress = config.showProgress,
            showDate = config.showDate,
            showActions = config.showActions,
            emergencyEnabled = config.emergencyEnabled,
            emergencyNumbers = config.emergencyNumbers,
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            progressPhase = phase,
            tickEpochMs = nowMs,
            pageIndex = pageIndex,
            pageCount = pageCount,
            tip = tip,
        )
    }

    /**
     * Today's habits and records for one profile, read ONCE and kept here. Renders and
     * − / + reuse it: a step saves one record and patches this copy (no reload). It reloads
     * only when the day, profile or habits change, or when another writer (Home, reminders,
     * sync) changed the records, which one small COUNT/SUM query detects.
     */
    private class DayCache(
        val profileId: Long,
        val date: java.time.LocalDate,
        val items: List<TrackingItemEntity>,
        val records: MutableMap<Long, List<RecordEntity>>,
    ) {
        fun apply(itemId: Long, change: RecordChange) {
            val list = records[itemId].orEmpty()
            records[itemId] = when (change) {
                is RecordChange.Inserted -> list + change.record
                is RecordChange.Deleted -> list.filterNot { it.id == change.id }
                is RecordChange.ValueChanged -> list.map { if (it.id == change.id) it.copy(value = change.value) else it }
            }
        }

        fun matches(signature: DaySignature): Boolean {
            val all = records.values.flatten()
            return all.size == signature.count &&
                (all.maxOfOrNull { it.id } ?: 0L) == signature.maxId &&
                all.sumOf { it.id } == signature.idSum &&
                kotlin.math.abs(all.sumOf { it.value } - signature.valueSum) < 1e-6
        }
    }

    private val dayLock = Mutex()
    private var day: DayCache? = null
    @Volatile private var itemsChanged = true

    init {
        database.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer("tracking_items") {
                override fun onInvalidated(tables: Set<String>) {
                    itemsChanged = true
                }
            },
        )
    }

    /** Call with [dayLock] held. */
    private suspend fun dayFor(profileId: Long): DayCache {
        val date = clock.today()
        val current = day?.takeIf { it.profileId == profileId && it.date == date }
        val itemsStale = itemsChanged
        itemsChanged = false
        val items = if (current != null && !itemsStale) current.items
        else database.items().observeEnabled(profileId).first()
        val signature = database.records().daySignature(profileId, date.toString())
        val records = if (current != null && current.matches(signature)) current.records
        else database.records().forDay(profileId, date.toString()).groupBy { it.itemId }.toMutableMap()
        if (current != null && items === current.items && records === current.records) return current
        return DayCache(profileId, date, items, records).also { day = it }
    }

    suspend fun widgetLines(
        profileId: Long,
        itemIds: List<Long>,
        limit: Int = 6,
    ): List<WidgetItemLine> = dayLock.withLock { linesFrom(dayFor(profileId), itemIds, limit) }

    private fun linesFrom(cache: DayCache, itemIds: List<Long>, limit: Int): List<WidgetItemLine> {
        val enabled = cache.items
        val selected = if (itemIds.isEmpty()) {
            enabled
        } else {
            itemIds.mapNotNull { id -> enabled.find { it.id == id } }
                // A design copied from another profile has foreign item ids: show this profile's items.
                .ifEmpty { enabled }
        }
        val locale = Locale.getDefault()
        return selected.take(limit).map { item -> lineFor(item, cache.records[item.id].orEmpty(), locale) }
    }

    private fun lineFor(item: TrackingItemEntity, records: List<RecordEntity>, locale: Locale): WidgetItemLine {
        val total = dayTotal(records.map { it.value }, Aggregation.valueOf(item.aggregation))
        val isDuration = item.type == ItemType.DURATION.name
        val goalType = runCatching { GoalType.valueOf(item.goalType) }.getOrDefault(GoalType.NONE)
        val hasGoal = goalType != GoalType.NONE && item.goal != null
        val snapshot = goalSnapshot(total, GoalSpec(goalType, item.goal, item.goalMax))
        val text = if (!total.hasData) {
            com.health.lifeplus.data.text.AppText.string(context, com.health.lifeplus.R.string.no_data)
        } else {
            formatLiveLine(
                shown = total.total,
                goal = item.goal,
                hasGoal = hasGoal,
                duration = isDuration,
                grouped = item.groupedNumbers,
                decimals = item.decimals,
                unitLabel = item.unitLabel,
                locale = locale,
            )
        }
        val bar = if (!hasGoal || !total.hasData || snapshot.fraction == null) {
            0f
        } else {
            snapshot.fraction.coerceIn(0.0, 1.0).toFloat()
        }
        val percent = snapshot.fraction?.let { (it * 100.0).toInt().coerceAtLeast(0) }
        val auto = item.builtInKey in AutoTrackedBuiltIns
        // Time-based habits (sleep, reading) can be added by hand with − / +, like on the Dashboard.
        val canAdjust = !auto
        return WidgetItemLine(
            itemId = item.id,
            title = item.title,
            iconKey = item.iconKey,
            category = item.category,
            colorKey = item.colorKey,
            totalText = text,
            goalText = null,
            percent = percent,
            hasData = total.hasData,
            hasGoal = hasGoal,
            barFraction = bar,
            met = snapshot.met,
            aboveGoal = snapshot.aboveGoal,
            step = item.step,
            canAdjust = canAdjust,
            canDecrease = canAdjust && canApplyDelta(total, -item.step, item.minValue, item.maxValue),
            canIncrease = canAdjust && canApplyDelta(total, item.step, item.minValue, item.maxValue),
        )
    }

    /** Today's tip from the cached day (same rules and text as Insights "Do next"); no query. */
    private fun tipFrom(cache: DayCache, private: Boolean): String {
        val items = cache.items.map { dashboardRepository.dashItem(it) }
        val dated = cache.records.values.flatten().map {
            com.health.lifeplus.domain.DatedRecord(itemId = it.itemId, date = cache.date, value = it.value)
        }
        val bundle = com.health.lifeplus.domain.buildPeriodStats(
            items, dated, com.health.lifeplus.domain.StatsPeriod.CUSTOM, cache.date, cache.date,
        )
        val content = healthContent.content.value
        val report = com.health.lifeplus.domain.buildInsightsReport(bundle, clock.time(), content, Locale.getDefault())
        return com.health.lifeplus.domain.buildTodayTip(report, private, content)
    }

    /**
     * True when the day copy still matches the database for its profile: a records change
     * that is already in the copy (the widget's own − / +) needs no widget reload.
     */
    suspend fun dayCopyIsCurrent(): Boolean = dayLock.withLock {
        val cache = day ?: return@withLock false
        if (cache.date != clock.today()) return@withLock false
        cache.matches(database.records().daySignature(cache.profileId, cache.date.toString()))
    }

    /** Today's tip for [profileId] (Widget Designer preview). */
    suspend fun todayTip(profileId: Long, private: Boolean): String =
        dayLock.withLock { tipFrom(dayFor(profileId), private) }

    /**
     * − / + from the widget: saves one record using the cached day, patches the cache, then
     * hands running widgets only that habit's new row and the tip, for one partial update.
     */
    /**
     * − / + tapped on the home widget [appWidgetId]. The step goes to the profile THAT widget
     * shows: a widget pinned to a fixed profile used to step the active profile instead, where
     * its habit does not exist, so its buttons stopped working after a profile switch.
     */
    suspend fun applyWidgetStep(appWidgetId: Int, itemId: Long, direction: Int): Boolean {
        val binding = database.widgetInstances().get(appWidgetId)?.takeIf { appWidgetId >= 0 }
        return applyStep(widgetProfileId(binding), itemId, direction)
    }

    suspend fun applyStep(profileId: Long, itemId: Long, direction: Int): Boolean {
        if (isWidgetLocked()) {
            // The unlock window ran out but the launcher still shows values (the relock job
            // can run late): redraw now so the tap shows the lock instead of doing nothing.
            refreshLifePlusWidgetsNow(context)
            return false
        }
        var delivered = false
        val saved = dayLock.withLock {
            val cache = dayFor(profileId)
            val item = cache.items.find { it.id == itemId } ?: return@withLock false
            val write = dashboardRepository.applyStep(
                profileId, dashboardRepository.dashItem(item), cache.date, cache.records[itemId].orEmpty(), direction,
            ) ?: return@withLock false
            cache.apply(itemId, write.change)
            // Running widgets get only what changed: this habit's row and the tip, both from
            // the day copy (no query). The widget sends the tip only if its wording changed.
            delivered = WidgetAnimStore.patch(
                WidgetAnimStore.StepPatch(
                    line = lineFor(item, cache.records[itemId].orEmpty(), Locale.getDefault()),
                    tip = runCatching { tipFrom(cache, private = false) }.getOrDefault(""),
                ),
            )
            true
        }
        when {
            // A widget with no running session has nothing to patch: it is started once.
            saved -> startIdleLifePlusWidgets(context)
            // Refused (habit removed, limit reached, day rolled over): the widget showed an
            // outdated row. Reload it so what is on screen matches what a tap can do.
            else -> refreshLifePlusWidgetsNow(context)
        }
        if (saved && !delivered) WidgetAnimStore.bump()
        return saved
    }
}

private const val MAX_WIDGET_LINES = 16
