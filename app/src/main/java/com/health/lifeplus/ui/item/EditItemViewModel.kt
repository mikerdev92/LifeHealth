package com.health.lifeplus.ui.item

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.ItemsRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.domain.HabitIconOptions
import com.health.lifeplus.domain.HabitIcons
import com.health.lifeplus.domain.hasCustomGoalMarker
import com.health.lifeplus.domain.withCustomGoalMarker
import com.health.lifeplus.domain.withoutCustomGoalMarker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditItemUiState(
    val loading: Boolean = true,
    val isDraft: Boolean = false,
    val title: String = "",
    val goal: String = "",
    val step: String = "1",
    val category: String = "digital",
    val iconKey: String = HabitIconOptions.first().key,
    val colorKey: String = "teal",
    val enabled: Boolean = false,
    val builtInKey: String? = null,
    val canDelete: Boolean = false,
)

@HiltViewModel
class EditItemViewModel @Inject constructor(
    private val itemsRepository: ItemsRepository,
    private val profilesRepository: ProfilesRepository,
    private val dashboardRepository: DashboardRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {
    private var itemId: Long = 0L
    private var entity: TrackingItemEntity? = null
    private var loadedKey: String? = null
    private val _state = MutableStateFlow(EditItemUiState())
    val state: StateFlow<EditItemUiState> = _state.asStateFlow()

    fun load(id: Long, draftCategory: String? = null) {
        val key = if (id > 0L) "id:$id" else "draft:${draftCategory.orEmpty()}:${System.nanoTime()}"
        // Existing habits: skip reload if already loaded. Drafts always reset so Cancel doesn't leak.
        if (id > 0L && loadedKey == "id:$id" && entity != null && !_state.value.loading) return
        loadedKey = if (id > 0L) "id:$id" else key
        itemId = id
        viewModelScope.launch {
            if (id <= 0L) {
                entity = null
                val category = draftCategory?.trim()?.lowercase().orEmpty().ifEmpty { "digital" }
                _state.value = EditItemUiState(
                    loading = false,
                    isDraft = true,
                    title = com.health.lifeplus.domain.Labels.text("newHabit", "New habit"),
                    goal = "",
                    step = "1",
                    category = category,
                    iconKey = HabitIconOptions.first().key,
                    colorKey = "teal",
                    enabled = false,
                    builtInKey = null,
                    canDelete = false,
                )
                return@launch
            }
            val item = itemsRepository.get(id)
            if (item == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            entity = item
            _state.value = EditItemUiState(
                loading = false,
                isDraft = false,
                title = item.title,
                goal = item.goal?.toString() ?: "",
                step = item.step.toInt().toString().takeIf { item.step == item.step.toInt().toDouble() }
                    ?: item.step.toString(),
                category = item.category,
                iconKey = item.iconKey,
                colorKey = item.colorKey,
                enabled = item.enabled,
                builtInKey = item.builtInKey,
                canDelete = item.builtInKey == null,
            )
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v) }
    fun setGoal(v: String) {
        _state.update { current ->
            val cleaned = v.filter { it.isDigit() || it == '.' }.take(8)
            val parsed = cleaned.toDoubleOrNull()
            val isCustom = current.builtInKey == null
            current.copy(
                goal = cleaned,
                enabled = if (isCustom) parsed != null else current.enabled,
            )
        }
    }
    fun setStep(v: String) {
        _state.update { current ->
            val cleaned = v.filter { it.isDigit() || it == '.' }.take(8)
            current.copy(step = cleaned.ifEmpty { "1" })
        }
    }
    fun setIconKey(v: String) = _state.update { it.copy(iconKey = v) }

    fun importIcon(uri: Uri) {
        viewModelScope.launch {
            val key = withContext(Dispatchers.IO) {
                HabitIcons.importFromUri(appContext, uri)
            } ?: return@launch
            _state.update { it.copy(iconKey = key) }
        }
    }

    fun importIconFile(path: String) {
        viewModelScope.launch {
            val key = withContext(Dispatchers.IO) {
                HabitIcons.importFromFile(appContext, java.io.File(path))
            } ?: return@launch
            _state.update { it.copy(iconKey = key) }
        }
    }

    fun setEnabled(v: Boolean) {
        _state.update { current ->
            val canEnable = current.builtInKey != null || current.goal.toDoubleOrNull() != null
            if (!canEnable && v) current else current.copy(enabled = v)
        }
    }

    fun resetFields() {
        viewModelScope.launch {
            val current = _state.value
            val key = current.builtInKey
            if (key != null) {
                val profileId = profilesRepository.ensureActiveProfile()
                val catalog = dashboardRepository.defaultCatalogValues(profileId, key)
                if (catalog != null) {
                    _state.update {
                        it.copy(
                            goal = catalog.goal?.let { g ->
                                if (g == g.toInt().toDouble()) g.toInt().toString() else g.toString()
                            }.orEmpty(),
                            step = if (catalog.step == catalog.step.toInt().toDouble()) {
                                catalog.step.toInt().toString()
                            } else {
                                catalog.step.toString()
                            },
                            iconKey = catalog.iconKey,
                            enabled = catalog.enabled,
                        )
                    }
                    return@launch
                }
            }
            _state.update {
                it.copy(
                    goal = "",
                    step = "1",
                    iconKey = HabitIconOptions.first().key,
                    enabled = false,
                )
            }
        }
    }

    fun save(onDone: () -> Unit) {
        viewModelScope.launch {
            val s = _state.value
            val goal = s.goal.toDoubleOrNull()
            val step = s.step.toDoubleOrNull()?.coerceAtLeast(0.000001) ?: 1.0
            val isCustom = s.builtInKey == null
            // Custom habits need a goal before they can be active.
            val enabled = if (isCustom) {
                goal != null && s.enabled
            } else {
                s.enabled
            }
            val notes = when {
                goal == null -> (entity?.notes ?: "").withoutCustomGoalMarker()
                entity?.notes?.hasCustomGoalMarker() == true || goal != entity?.goal ->
                    (entity?.notes ?: "").withCustomGoalMarker()
                else -> entity?.notes.orEmpty()
            }

            if (s.isDraft || entity == null) {
                val profileId = profilesRepository.ensureActiveProfile()
                itemsRepository.createCustomHabit(
                    profileId = profileId,
                    category = s.category,
                    title = s.title.trim().ifEmpty { com.health.lifeplus.domain.Labels.text("newHabit", "New habit") },
                    iconKey = s.iconKey,
                    colorKey = s.colorKey,
                    step = step,
                    goal = goal,
                    enabled = enabled,
                    notes = notes,
                )
            } else {
                val base = entity ?: return@launch
                itemsRepository.update(
                    base.copy(
                        title = s.title.trim().ifEmpty { base.title },
                        goal = goal,
                        step = step,
                        category = s.category.lowercase().trim().ifEmpty { base.category },
                        colorKey = s.colorKey,
                        iconKey = s.iconKey,
                        enabled = enabled,
                        showOnWidget = enabled,
                        notes = notes,
                    ),
                )
            }
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            val s = _state.value
            if (!s.canDelete || s.isDraft) {
                onDone()
                return@launch
            }
            val profileId = profilesRepository.ensureActiveProfile()
            itemsRepository.delete(profileId, itemId)
            onDone()
        }
    }
}
