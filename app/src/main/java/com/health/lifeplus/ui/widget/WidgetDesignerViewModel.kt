package com.health.lifeplus.ui.widget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.widget.WidgetConfig
import com.health.lifeplus.widget.WidgetLayoutSize
import com.health.lifeplus.widget.WidgetRepository
import com.health.lifeplus.widget.WidgetSurfaceStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

data class DesignerItem(
    val id: Long,
    val title: String,
    val selected: Boolean,
)

data class WidgetDesignerState(
    val layoutSize: WidgetLayoutSize = WidgetLayoutSize.MEDIUM,
    val style: WidgetSurfaceStyle = WidgetSurfaceStyle.GLASS,
    val palette: String = "SUNSET",
    val items: List<DesignerItem> = emptyList(),
    val saving: Boolean = false,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class WidgetDesignerViewModel @Inject constructor(
    private val widgetRepository: WidgetRepository,
    private val profilesRepository: ProfilesRepository,
    private val dashboardRepository: DashboardRepository,
) : ViewModel() {
    private val draft = MutableStateFlow(WidgetConfig())
    private val saving = MutableStateFlow(false)

    val state: StateFlow<WidgetDesignerState> = combine(
        profilesRepository.activeProfileId.flatMapLatest { profileId ->
            dashboardRepository.observeCatalog(profileId).map { profileId to it }
        },
        draft,
        saving,
    ) { (profileId, catalog), config, isSaving ->
        val selected = config.itemIds.toSet()
        WidgetDesignerState(
            layoutSize = config.layoutSize,
            style = config.style,
            palette = config.palette,
            items = catalog.filter { it.enabled }.map {
                DesignerItem(id = it.id, title = it.title, selected = it.id in selected)
            },
            saving = isSaving,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WidgetDesignerState())

    init {
        viewModelScope.launch {
            draft.value = widgetRepository.loadConfig(com.health.lifeplus.widget.WIDGET_DESIGNER_TEMPLATE_ID)
        }
    }

    fun setLayout(size: WidgetLayoutSize) {
        draft.update { it.copy(layoutSize = size) }
    }

    fun setStyle(style: WidgetSurfaceStyle) {
        draft.update { it.copy(style = style) }
    }

    fun setPalette(palette: String) {
        draft.update { it.copy(palette = palette) }
    }

    fun toggleItem(id: Long) {
        draft.update { config ->
            val ids = config.itemIds.toMutableList()
            if (!ids.remove(id)) ids.add(id)
            config.copy(itemIds = ids)
        }
    }

    fun moveItemUp(id: Long) {
        draft.update { config ->
            val ids = config.itemIds.toMutableList()
            val i = ids.indexOf(id)
            if (i > 0) {
                ids.removeAt(i)
                ids.add(i - 1, id)
            }
            config.copy(itemIds = ids)
        }
    }

    fun save() {
        viewModelScope.launch {
            saving.value = true
            widgetRepository.saveDesignerConfig(draft.value)
            saving.value = false
        }
    }
}