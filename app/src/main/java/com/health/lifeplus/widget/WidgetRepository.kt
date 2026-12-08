package com.health.lifeplus.widget

import android.content.Context
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.WidgetInstanceEntity
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.dayTotal
import com.health.lifeplus.domain.model.Aggregation
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

data class WidgetItemLine(
    val itemId: Long,
    val title: String,
    val totalText: String,
    val step: Double,
)

data class WidgetRenderState(
    val locked: Boolean,
    val lines: List<WidgetItemLine>,
    val layoutSize: WidgetLayoutSize,
    val style: WidgetSurfaceStyle,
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
        refreshLifePlusWidgets(context)
    }

    suspend fun provisionInstanceForWidget(appWidgetId: Int) {
        if (database.widgetInstances().get(appWidgetId) != null) return
        val template = database.widgetInstances().get(WIDGET_DESIGNER_TEMPLATE_ID)
        val base = template?.toConfig() ?: WidgetConfig()
        val profileId = base.profileId ?: activeProfileId()
        database.widgetInstances().upsert(
            base.copy(profileId = profileId).toEntity(appWidgetId),
        )
    }

    suspend fun deleteInstance(appWidgetId: Int) {
        if (appWidgetId == WIDGET_DESIGNER_TEMPLATE_ID) return
        database.widgetInstances().delete(appWidgetId)
    }

    suspend fun renderState(appWidgetId: Int): WidgetRenderState {
        val locked = isWidgetLocked()
        val config = loadConfig(appWidgetId)
        val profileId = config.profileId ?: activeProfileId()
        val lines = if (locked) {
            emptyList()
        } else {
            widgetLines(profileId, config.itemIds, lineLimit(config.layoutSize))
        }
        return WidgetRenderState(
            locked = locked,
            lines = lines,
            layoutSize = config.layoutSize,
            style = config.style,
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
            val text = if (total.hasData) {
                "${total.total} ${item.unitLabel}"
            } else {
                context.getString(com.health.lifeplus.R.string.no_data)
            }
            WidgetItemLine(itemId = item.id, title = item.title, totalText = text, step = item.step)
        }
    }

    suspend fun applyStep(profileId: Long, itemId: Long, direction: Int): Boolean {
        if (isWidgetLocked()) return false
        dashboardRepository.applyStep(profileId, itemId, clock.today(), direction)
        refreshLifePlusWidgets(context)
        return true
    }

}

private fun lineLimit(size: WidgetLayoutSize): Int = when (size) {
    WidgetLayoutSize.SMALL -> 2
    WidgetLayoutSize.MEDIUM -> 5
    WidgetLayoutSize.LARGE -> 8
}