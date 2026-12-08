package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.health.lifeplus.data.CatalogHabit

data class HabitsUiState(
    val loading: Boolean = true,
    val habits: List<CatalogHabit> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val repository: DashboardRepository,
) : ViewModel() {
    private val profileId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<HabitsUiState> = combine(
        profileId,
        profileId.flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else repository.observeCatalog(id)
        },
    ) { id, habits ->
        HabitsUiState(loading = id == null, habits = habits)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    init {
        viewModelScope.launch {
            profileId.value = repository.ensureSeeded()
        }
    }

    fun setEnabled(itemId: Long, enabled: Boolean) {
        val id = profileId.value ?: return
        viewModelScope.launch {
            repository.setHabitEnabled(id, itemId, enabled)
        }
    }
}
