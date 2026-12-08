package com.health.lifeplus.ui.item

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.ItemsRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.TrackingItemEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditItemUiState(
    val loading: Boolean = true,
    val title: String = "",
    val goal: String = "",
    val step: String = "",
    val colorKey: String = "water",
    val enabled: Boolean = true,
    val archived: Boolean = false,
)

@HiltViewModel
class EditItemViewModel @Inject constructor(
    private val itemsRepository: ItemsRepository,
    private val profilesRepository: ProfilesRepository,
) : ViewModel() {
    private var itemId: Long = 0L
    private var entity: TrackingItemEntity? = null
    private val _state = MutableStateFlow(EditItemUiState())
    val state: StateFlow<EditItemUiState> = _state.asStateFlow()

    fun load(id: Long) {
        if (itemId == id && entity != null) return
        itemId = id
        viewModelScope.launch {
            val item = itemsRepository.get(itemId)
            if (item == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            entity = item
            _state.update {
                EditItemUiState(
                    loading = false,
                    title = item.title,
                    goal = item.goal?.toString() ?: "",
                    step = item.step.toString(),
                    colorKey = item.colorKey,
                    enabled = item.enabled,
                    archived = item.archived,
                )
            }
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v) }
    fun setGoal(v: String) = _state.update { it.copy(goal = v) }
    fun setStep(v: String) = _state.update { it.copy(step = v) }
    fun setColorKey(v: String) = _state.update { it.copy(colorKey = v) }
    fun setEnabled(v: Boolean) = _state.update { it.copy(enabled = v) }

    fun save(onDone: () -> Unit) {
        viewModelScope.launch {
            val base = entity ?: return@launch
            val goal = _state.value.goal.toDoubleOrNull()
            val step = _state.value.step.toDoubleOrNull() ?: base.step
            itemsRepository.update(
                base.copy(
                    title = _state.value.title.trim().ifEmpty { base.title },
                    goal = goal,
                    step = step,
                    colorKey = _state.value.colorKey,
                    enabled = _state.value.enabled,
                    showOnWidget = _state.value.enabled,
                ),
            )
            onDone()
        }
    }

    fun archive(onDone: () -> Unit) {
        viewModelScope.launch {
            val profileId = profilesRepository.ensureActiveProfile()
            itemsRepository.setArchived(profileId, itemId, true)
            onDone()
        }
    }
}