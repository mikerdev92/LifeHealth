package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.HealthContentRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.domain.InsightFinding
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.buildInsights
import com.health.lifeplus.domain.periodBounds
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(
    val loading: Boolean = true,
    val findings: List<InsightFinding> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
    private val clock: DeviceClock,
    private val healthContent: HealthContentRepository,
) : ViewModel() {
    val uiState: StateFlow<InsightsUiState> = profilesRepository.activeProfileId
        .flatMapLatest { id ->
            val (from, to) = periodBounds(clock.today(), StatsPeriod.WEEK)
            // Re-render whenever the editable health_content.json changes.
            combine(repository.observePeriodStats(id, StatsPeriod.WEEK, from, to), healthContent.content) { bundle, content ->
                InsightsUiState(loading = false, findings = buildInsights(bundle, content))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())
}