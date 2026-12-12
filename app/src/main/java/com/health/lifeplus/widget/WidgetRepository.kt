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

    suspend fun renderState(appWidgetId: Int): WidgetRenderState {
        val locked = isWidgetLocked()
        val binding = database.widgetInstances().get(appWidgetId)?.takeIf { appWidgetId >= 0 }
        val profileId = widgetProfileId(binding)
        val config = loadConfig(appWidgetId)
        // All selected items; the widget shows as many as its height fits (rows never shrink).
        val lines = if (locked) emptyList() else widgetLines(profileId, config.itemIds, limit = MAX_WIDGET_LINES)
        val pageIndex = 0
        val pageCount = 1
        val now = java.time.LocalTime.now()
        val dateLabel = clock.today().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
        val timeLabel = now.format(DateTimeFormatter.ofPattern("h:mm:ss a", Locale.getDefault()))
        val nowMs = System.currentTimeMillis()
        val phase = ((nowMs % 2_600L) / 2_600f).coerceIn(0f, 1f)
        val environment = storedWidgetEnvironment(config.palette)
        val profilePrefs = preferences.preferencesForProfile(profileId)
        val effects = profilePrefs.effectsLevel ?: deviceProfiler.quickRecommendation().level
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
        )
    }

    suspend fun widgetLines(
        profileId: Long,
        itemIds: List<Long>,
        limit: Int = 6,
    ): List<WidgetItemLine> {
        val date = clock.today().toString()
        val enabled = database.items().observeEnabled(profileId).first()
        val selected = if (itemIds.isEmpty()) {
            enabled
        } else {
            itemIds.mapNotNull { id -> enabled.find { it.id == id } }
                // A design copied from another profile has foreign item ids: show this profile's items.
                .ifEmpty { enabled }
        }
        return selected.take(limit).map { item ->
            val records = database.records().forItemDay(profileId, date, item.id)
            val total = dayTotal(records.map { it.value }, Aggregation.valueOf(item.aggregation))
            val isDuration = item.type == ItemType.DURATION.name
            val goalType = runCatching { GoalType.valueOf(item.goalType) }.getOrDefault(GoalType.NONE)
            val hasGoal = goalType != GoalType.NONE && item.goal != null
            val snapshot = goalSnapshot(total, GoalSpec(goalType, item.goal, item.goalMax))
            val locale = Locale.getDefault()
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
            WidgetItemLine(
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
    }

    suspend fun applyStep(profileId: Long, itemId: Long, direction: Int): Boolean {
        if (isWidgetLocked()) return false
        val undo = dashboardRepository.applyStep(profileId, itemId, clock.today(), direction)
        refreshLifePlusWidgetsNow(context)
        return undo != null
    }
}

private const val MAX_WIDGET_LINES = 16
