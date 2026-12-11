package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.domain.AnalysisRange
import com.health.lifeplus.domain.HabitAnalysis
import com.health.lifeplus.domain.buildHabitAnalysis
import com.health.lifeplus.domain.previousBounds
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HabitDetailUiState(
    val loading: Boolean = true,
    val range: AnalysisRange = AnalysisRange.MONTH,
    val analysis: HabitAnalysis? = null,
    val reminders: List<ReminderEntity> = emptyList(),
    val missing: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitDetailViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val itemId = MutableStateFlow<Long?>(null)
    private val range = MutableStateFlow(AnalysisRange.MONTH)

    fun open(id: Long) {
        itemId.value = id
    }

    fun setRange(value: AnalysisRange) {
        range.value = value
    }

    val uiState: StateFlow<HabitDetailUiState> = combine(
        profilesRepository.activeProfileId,
        itemId.filterNotNull(),
        range,
        ::Triple,
    ).flatMapLatest { (profileId, id, chosen) ->
        val today = clock.today()
        val from = today.minusDays(chosen.days - 1L)
        // Load the previous period too, for the trend comparison.
        val (prevFrom, _) = previousBounds(from, today)
        combine(
            repository.observeItem(id),
            repository.observeItemTimeline(profileId, id, prevFrom, today),
            repository.observeItemReminders(profileId, id),
        ) { item, records, reminders ->
            if (item == null) {
                HabitDetailUiState(loading = false, range = chosen, missing = true)
            } else {
                HabitDetailUiState(
                    loading = false,
                    range = chosen,
                    analysis = buildHabitAnalysis(item, records, chosen, today, Locale.getDefault()),
                    reminders = reminders,
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitDetailUiState())
}
