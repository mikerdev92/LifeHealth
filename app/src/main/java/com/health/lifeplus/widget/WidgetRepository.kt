package com.health.lifeplus.widget

import android.content.Context
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.dayTotal
import com.health.lifeplus.domain.formatMinutes
import com.health.lifeplus.domain.formatPlain
import com.health.lifeplus.domain.model.Aggregation
import com.health.lifeplus.domain.model.GoalType
import com.health.lifeplus.domain.model.ItemType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

data class WidgetItemLine(
    val itemId: Long,
    val title: String,
    val iconKey: String,
    val totalText: String,
    val goalText: String?,
    val percent: Int?,
    val step: Double,
    val canAdjust: Boolean,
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
) {
    suspend fun activeProfileId(): Long = profilesRepository.ensureActiveProfile()

    suspend fun isWidgetLocked(): Boolean {
        val prefs = preferences.preferences.first()
        return !prefs.widgetUnlocked()
    }

    suspend fun loadConfig(appWidgetId: Int): WidgetConfig {
        val stored = database.widgetInstances().get(appWidgetId)
            ?: database.widgetInstances().get(WIDGET_DESIGNER_TEMPLATE_ID)
        return stored?.toConfig() ?: WidgetConfig()
    }

    suspend fun saveDesignerConfig(config: WidgetConfig) {
        database.widgetInstances().upsert(config.toEntity(WIDGET_DESIGNER_TEMPLATE_ID))
        database.widgetInstances().all().forEach { entity ->
            if (entity.appWidgetId != WIDGET_DESIGNER_TEMPLATE_ID) {
                val next = if (config.profileMode == "fixed") {
                    config
                } else {
                    config.copy(profileMode = "active", profileId = null)
                }
                database.widgetInstances().upsert(next.toEntity(entity.appWidgetId))
            }
        }
        refreshLifePlusWidgets(context)
    }

    suspend fun provisionInstanceForWidget(appWidgetId: Int) {
        if (database.widgetInstances().get(appWidgetId) != null) return
        val template = database.widgetInstances().get(WIDGET_DESIGNER_TEMPLATE_ID)
        val base = template?.toConfig() ?: WidgetConfig()
        val profileId = when {
            base.profileMode == "fixed" && base.profileId != null -> base.profileId
            else -> activeProfileId()
        }
        database.widgetInstances().upsert(
            base.copy(
                profileMode = if (base.profileMode == "fixed") "fixed" else "active",
                profileId = if (base.profileMode == "fixed") profileId else null,
            ).toEntity(appWidgetId),
        )
    }

    suspend fun deleteInstance(appWidgetId: Int) {
        if (appWidgetId == WIDGET_DESIGNER_TEMPLATE_ID) return
        database.widgetInstances().delete(appWidgetId)
    }

    suspend fun renderState(appWidgetId: Int): WidgetRenderState {
        val locked = isWidgetLocked()
        val config = loadConfig(appWidgetId)
        val profileId = when {
            config.profileMode == "fixed" && config.profileId != null -> config.profileId
            else -> activeProfileId()
        }
        val pageSize = lineLimit(config.layoutSize)
        val allLines = if (locked) {
            emptyList()
        } else {
            widgetLines(profileId, config.itemIds, limit = 64)
        }
        val pageCount = maxOf(1, (allLines.size + pageSize - 1) / pageSize)
        val pageIndex = if (locked || allLines.isEmpty()) {
            0
        } else {
            WidgetPageStore.page(context, appWidgetId).coerceIn(0, pageCount - 1)
        }
        val lines = if (locked) {
            emptyList()
        } else {
            allLines.drop(pageIndex * pageSize).take(pageSize)
        }
        val now = java.time.LocalTime.now()
        val dateLabel = clock.today().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
        val timeLabel = now.format(DateTimeFormatter.ofPattern("h:mm:ss a", Locale.getDefault()))
        val nowMs = System.currentTimeMillis()
        val phase = ((nowMs % 2_600L) / 2_600f).coerceIn(0f, 1f)
        return WidgetRenderState(
            locked = locked,
            lines = lines,
            layoutSize = config.layoutSize,
            style = config.style,
            opacityPercent = config.opacityPercent,
            environment = storedWidgetEnvironment(config.palette),
            showProgress = config.showProgress,
            showDate = config.showDate,
            showActions = config.showActions,
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            progressPhase = phase,
            tickEpochMs = nowMs xor WidgetAnimStore.generation,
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
        }
        return selected.take(limit).map { item ->
            val records = database.records().forItemDay(profileId, date, item.id)
            val total = dayTotal(records.map { it.value }, Aggregation.valueOf(item.aggregation))
            val isDuration = item.type == ItemType.DURATION.name
            val goal = item.goal
            val currentLabel = if (isDuration) {
                formatMinutes(if (total.hasData) total.total else 0.0)
            } else {
                formatPlain(if (total.hasData) total.total else 0.0, item.decimals, Locale.getDefault())
            }
            val goalLabel = goal?.let {
                if (isDuration) formatMinutes(it) else formatPlain(it, item.decimals, Locale.getDefault())
            }
            val text = when {
                goalLabel != null && !isDuration -> "$currentLabel / $goalLabel ${item.unitLabel}".trim()
                goalLabel != null -> "$currentLabel / $goalLabel"
                total.hasData -> if (isDuration) currentLabel else "$currentLabel ${item.unitLabel}".trim()
                else -> context.getString(com.health.lifeplus.R.string.no_data)
            }
            val percent = if (
                goal != null &&
                item.goalType != GoalType.NONE.name &&
                goal > 0.0
            ) {
                ((total.total / goal) * 100.0).roundToInt().coerceAtLeast(0)
            } else {
                null
            }
            WidgetItemLine(
                itemId = item.id,
                title = item.title,
                iconKey = item.iconKey,
                totalText = text,
                goalText = goalLabel,
                percent = WidgetAnimStore.displayPercent(item.id, percent),
                step = item.step,
                // Count habits always step from the widget; duration stays app/session based.
                canAdjust = item.type != ItemType.DURATION.name,
            )
        }
    }

    suspend fun applyStep(profileId: Long, itemId: Long, direction: Int): Boolean {
        if (isWidgetLocked()) return false
        dashboardRepository.applyStep(profileId, itemId, clock.today(), direction)
        val lines = widgetLines(profileId, listOf(itemId), limit = 1)
        val percent = lines.firstOrNull()?.percent
        if (percent != null) {
            WidgetAnimStore.setPulse(itemId, percent.coerceIn(0, 100))
        } else {
            WidgetAnimStore.bump()
        }
        refreshLifePlusWidgetsNow(context)
        WidgetClock.schedule(context)
        WidgetTicker.start(context)
        return true
    }
}

private fun lineLimit(size: WidgetLayoutSize): Int = when (size) {
    WidgetLayoutSize.SMALL -> 2
    WidgetLayoutSize.MEDIUM -> 5
    WidgetLayoutSize.LARGE -> 8
}
