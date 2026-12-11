package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.domain.BalanceRange
import com.health.lifeplus.domain.HabitBalance
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.buildHabitBalance
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The habit-balance polygon on Stats: which habits you keep up, over 7 / 15 / 30 days. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitBalanceViewModel @Inject constructor(
    private val repository: DashboardRepository,
    profilesRepository: ProfilesRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val _range = MutableStateFlow(BalanceRange.WEEK)

    /** Chosen window: 7, 15 or 30 days. */
    val range: StateFlow<BalanceRange> = _range.asStateFlow()

    fun select(range: BalanceRange) {
        _range.value = range
    }

    val balance: StateFlow<HabitBalance?> = combine(profilesRepository.activeProfileId, _range, ::Pair)
        .flatMapLatest { (profileId, range) ->
            val today = clock.today()
            repository.observePeriodStats(profileId, StatsPeriod.CUSTOM, today.minusDays(range.days - 1L), today)
                .map<_, HabitBalance?> { buildHabitBalance(it, range) }
        }
        // The stats flow re-emits on every database/text change; only redraw when numbers change.
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
