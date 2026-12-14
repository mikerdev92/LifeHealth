package com.health.lifeplus.ui.widget

import com.health.lifeplus.data.text.refreshOnTextChange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.widget.storedWidgetEnvironment
import com.health.lifeplus.widget.normalizeEmergencyNumber
import com.health.lifeplus.widget.WidgetConfig
import com.health.lifeplus.widget.WidgetItemLine
import com.health.lifeplus.widget.WidgetLayoutSize
import com.health.lifeplus.widget.WidgetRepository
import com.health.lifeplus.widget.WidgetSurfaceStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DesignerItem(
    val id: Long,
    val title: String,
    val iconKey: String,
    val colorKey: String,
    val unitLabel: String,
    val goal: Double?,
    val selected: Boolean,
    val orderIndex: Int,
)

data class WidgetDesignerState(
    val layoutSize: WidgetLayoutSize = WidgetLayoutSize.MEDIUM,
    val style: WidgetSurfaceStyle = WidgetSurfaceStyle.GLASS,
    val environment: AppEnvironment = AppEnvironment.LIGHT,
    val opacityPercent: Int = 88,
    val showProgress: Boolean = true,
    val showDate: Boolean = true,
    val showActions: Boolean = true,
    val emergencyEnabled: Boolean = false,
    val emergencyNumbers: List<String> = emptyList(),
    val followActiveProfile: Boolean = true,
    val items: List<DesignerItem> = emptyList(),
    val lines: List<WidgetItemLine> = emptyList(),
    /** Today's sliding tip, as the home widget shows it unlocked. */
    val tip: String = "",
    val saving: Boolean = false,
    val savedMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WidgetDesignerViewModel @Inject constructor(
    private val widgetRepository: WidgetRepository,
    private val profilesRepository: ProfilesRepository,
    private val dashboardRepository: DashboardRepository,
) : ViewModel() {
    private val draft = MutableStateFlow(WidgetConfig())
    private val saving = MutableStateFlow(false)
    private val savedMessage = MutableStateFlow<String?>(null)
    private val liveLines = MutableStateFlow<List<WidgetItemLine>>(emptyList())
    private val liveTip = MutableStateFlow("")

    val state: StateFlow<WidgetDesignerState> = combine(
        profilesRepository.activeProfileId.flatMapLatest { profileId ->
            dashboardRepository.observeCatalog(profileId).refreshOnTextChange()
        },
        draft,
        saving,
        savedMessage,
        combine(liveLines, liveTip, ::Pair),
    ) { catalog, config, isSaving, message, lines ->
        val selectedIds = config.itemIds
        val selectedSet = selectedIds.toSet()
        val byId = catalog.filter { it.enabled }.associateBy { it.id }
        val orderedSelected = selectedIds.mapIndexedNotNull { index, id ->
            byId[id]?.let {
                DesignerItem(it.id, com.health.lifeplus.domain.Labels.habitTitle(it.builtInKey, it.title), it.iconKey, it.colorKey, it.unitLabel, it.goal, selected = true, orderIndex = index)
            }
        }
        val rest = catalog.filter { it.enabled && it.id !in selectedSet }.map {
            DesignerItem(it.id, com.health.lifeplus.domain.Labels.habitTitle(it.builtInKey, it.title), it.iconKey, it.colorKey, it.unitLabel, it.goal, selected = false, orderIndex = Int.MAX_VALUE)
        }
        WidgetDesignerState(
            layoutSize = config.layoutSize,
            style = config.style,
            environment = storedWidgetEnvironment(config.palette),
            opacityPercent = config.opacityPercent,
            showProgress = config.showProgress,
            showDate = config.showDate,
            showActions = config.showActions,
            emergencyEnabled = config.emergencyEnabled,
            emergencyNumbers = config.emergencyNumbers,
            followActiveProfile = config.profileMode != "fixed",
            items = orderedSelected + rest,
            lines = lines.first,
            tip = lines.second,
            saving = isSaving,
            savedMessage = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WidgetDesignerState())

    /** Profile whose widget design is being edited; follows the active profile. */
    private var editingProfileId: Long? = null

    init {
        viewModelScope.launch {
            // Each profile has its own widget design: reload the draft when the profile changes.
            profilesRepository.activeProfileId.distinctUntilChanged().collect { profileId ->
                editingProfileId = profileId
                draft.value = widgetRepository.loadDesignerConfig(profileId)
                savedMessage.value = null
            }
        }
        // Only the habit selection changes the preview rows. Before, every draft change (each
        // tick of the opacity slider, every switch) reloaded all rows and rebuilt the whole
        // insights report for the tip, one after another, so the preview lagged behind.
        viewModelScope.launch {
            combine(
                profilesRepository.activeProfileId.distinctUntilChanged(),
                draft.map { it.itemIds }.distinctUntilChanged(),
                ::Pair,
            ).collectLatest { (profileId, itemIds) ->
                liveLines.value = runCatching {
                    widgetRepository.widgetLines(profileId, itemIds, limit = 16)
                }.getOrDefault(emptyList())
            }
        }
        // The tip depends on the profile's day, not on the design: once per profile.
        viewModelScope.launch {
            profilesRepository.activeProfileId.distinctUntilChanged().collectLatest { profileId ->
                liveTip.value = runCatching { widgetRepository.todayTip(profileId, private = false) }.getOrDefault("")
            }
        }
    }

    fun setLayout(size: WidgetLayoutSize) {
        draft.update { it.copy(layoutSize = size) }
        clearSaved()
    }

    fun setStyle(style: WidgetSurfaceStyle) {
        draft.update { it.copy(style = style) }
        clearSaved()
    }

    fun setEnvironment(environment: AppEnvironment) {
        draft.update { it.copy(palette = environment.name) }
        clearSaved()
    }

    fun setOpacity(percent: Int) {
        draft.update { it.copy(opacityPercent = percent.coerceIn(40, 100)) }
        clearSaved()
    }

    fun setShowProgress(enabled: Boolean) {
        draft.update { it.copy(showProgress = enabled) }
        clearSaved()
    }

    fun setShowDate(enabled: Boolean) {
        draft.update { it.copy(showDate = enabled) }
        clearSaved()
    }

    fun setShowActions(enabled: Boolean) {
        draft.update { it.copy(showActions = enabled) }
        clearSaved()
    }

    fun setEmergencyEnabled(enabled: Boolean) {
        draft.update { it.copy(emergencyEnabled = enabled) }
        clearSaved()
    }

    fun addEmergencyNumber(raw: String) {
        val number = normalizeEmergencyNumber(raw)
        if (number.count(Char::isDigit) < 3) return
        draft.update { config ->
            val existing = config.emergencyNumbers.map(::normalizeEmergencyNumber)
            if (number in existing) {
                config.copy(emergencyEnabled = true)
            } else {
                config.copy(
                    emergencyEnabled = true,
                    emergencyNumbers = config.emergencyNumbers + number,
                )
            }
        }
        clearSaved()
    }

    fun removeEmergencyNumber(number: String) {
        val target = normalizeEmergencyNumber(number)
        draft.update { config ->
            config.copy(
                emergencyNumbers = config.emergencyNumbers.filter { normalizeEmergencyNumber(it) != target },
            )
        }
        clearSaved()
    }

    fun setFollowActiveProfile(follow: Boolean) {
        viewModelScope.launch {
            val profileId = if (follow) null else widgetRepository.activeProfileId()
            draft.update {
                it.copy(
                    profileMode = if (follow) "active" else "fixed",
                    profileId = profileId,
                )
            }
            clearSaved()
        }
    }

    fun toggleItem(id: Long) {
        draft.update { config ->
            val ids = config.itemIds.toMutableList()
            if (!ids.remove(id)) ids.add(id)
            config.copy(itemIds = ids)
        }
        clearSaved()
    }

    /** Sets the order of the widget's items after a drag-and-drop (one update on release). */
    fun reorderItems(orderedIds: List<Long>) {
        draft.update { config ->
            val moved = orderedIds.filter { it in config.itemIds }
            config.copy(itemIds = moved + config.itemIds.filter { it !in moved })
        }
        clearSaved()
    }

    fun save() {
        viewModelScope.launch {
            saving.value = true
            val profileId = editingProfileId ?: widgetRepository.activeProfileId()
            widgetRepository.saveDesignerConfig(profileId, draft.value)
            saving.value = false
            savedMessage.value = "saved"
        }
    }

    fun clearSaved() {
        savedMessage.value = null
    }
}
