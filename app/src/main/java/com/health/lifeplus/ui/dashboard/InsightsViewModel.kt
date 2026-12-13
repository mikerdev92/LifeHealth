package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.HealthContentRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.domain.InsightFinding
import com.health.lifeplus.domain.InsightsReport
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.buildInsights
import com.health.lifeplus.domain.buildInsightsReport
import com.health.lifeplus.domain.periodBounds
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(
    val loading: Boolean = true,
    /** Today's status, actions, too-much, lately-missed and every habit's row. */
    val report: InsightsReport? = null,
    /** This ISO week compared with the last one. */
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
            val today = clock.today()
            val (from, to) = periodBounds(today, StatsPeriod.WEEK)
            // One read for both: the last 7 days (today's status, recent days per habit)
            // and this ISO week. Re-renders when records or the text database change.
            val bundles = repository.observePeriodStatsMany(
                id,
                listOf(
                    Triple(StatsPeriod.CUSTOM, today.minusDays(6), today),
                    Triple(StatsPeriod.WEEK, from, to),
                ),
            )
            combine(bundles, healthContent.content) { (last7, isoWeek), content ->
                InsightsUiState(
                    loading = false,
                    report = buildInsightsReport(last7, clock.time(), content, Locale.getDefault()),
                    findings = buildInsights(isoWeek, content),
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())
}
