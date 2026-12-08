package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.CatalogHabit
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.ProfilesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitsUiState(
    val loading: Boolean = true,
    val habits: List<CatalogHabit> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
) : ViewModel() {
    val uiState: StateFlow<HabitsUiState> = profilesRepository.activeProfileId
        .flatMapLatest { id -> repository.observeCatalog(id).map { HabitsUiState(loading = false, habits = it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    fun setEnabled(itemId: Long, enabled: Boolean) {
        viewModelScope.launch {
            val profileId = profilesRepository.ensureActiveProfile()
            repository.setHabitEnabled(profileId, itemId, enabled)
        }
    }
}