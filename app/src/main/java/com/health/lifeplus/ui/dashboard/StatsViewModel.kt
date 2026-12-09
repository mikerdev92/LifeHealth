package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.PhoneActivitySyncRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.PeriodBundle
import com.health.lifeplus.domain.StatsChartType
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.TrackingCategoryOrder
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PhoneAccessState(
    val calls: Boolean = false,
    val messages: Boolean = false,
    val screen: Boolean = false,
) {
    fun deniedFor(builtInKey: String?): Boolean = when (builtInKey) {
        "calls", "call_minutes" -> !calls
        "messages" -> !messages
        "screen" -> !screen
        else -> false
    }
}

data class StatsUiState(
    val loading: Boolean = true,
    val frequency: StatsPeriod = StatsPeriod.DAY,
    val chartType: StatsChartType = StatsChartType.BAR,
    val from: LocalDate = LocalDate.now().minusDays(6),
    val to: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val bundle: PeriodBundle? = null,
    val categoryOrder: List<String> = TrackingCategoryOrder,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
    private val phoneActivitySyncRepository: PhoneActivitySyncRepository,
    private val preferences: PreferencesRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val frequency = MutableStateFlow(StatsPeriod.DAY)
    private val chartType = MutableStateFlow(StatsChartType.BAR)
    private val from = MutableStateFlow(clock.today().minusDays(6))
    private val to = MutableStateFlow(clock.today())

    private val rangeFlow = combine(from, to, frequency) { start, end, freq ->
        val ordered = if (start.isAfter(end)) end to start else start to end
        RangeSpec(freq, ordered.first, ordered.second)
    }

    private val bundleFlow = combine(profilesRepository.activeProfileId, rangeFlow) { id, range ->
        id to range
    }.flatMapLatest { (id, range) ->
        repository.observePeriodStats(id, StatsPeriod.CUSTOM, range.from, range.to)
    }

    val uiState: StateFlow<StatsUiState> = combine(
        rangeFlow,
        chartType,
        bundleFlow,
        profilesRepository.activeProfileId.flatMapLatest { preferences.observeHabitCategoryOrder(it) },
    ) { range, chart, bundle, categoryOrder ->
        StatsUiState(
            loading = false,
            frequency = range.frequency,
            chartType = chart,
            from = range.from,
            to = range.to,
            today = clock.today(),
            bundle = bundle,
            categoryOrder = categoryOrder,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        StatsUiState(
            from = clock.today().minusDays(6),
            to = clock.today(),
            today = clock.today(),
        ),
    )

    init {
        refreshPhoneData()
    }

    fun setFrequency(value: StatsPeriod) {
        if (value == StatsPeriod.CUSTOM) return
        frequency.value = value
    }

    fun setChartType(value: StatsChartType) {
        chartType.value = value
    }

    fun setRange(start: LocalDate, end: LocalDate) {
        val today = clock.today()
        val a = start.coerceAtMost(today)
        val b = end.coerceAtMost(today)
        if (a.isAfter(b)) {
            from.value = b
            to.value = a
        } else {
            from.value = a
            to.value = b
        }
        refreshPhoneData()
    }

    fun shiftRange(direction: Int) {
        val span = ChronoUnit.DAYS.between(from.value, to.value).coerceAtLeast(0)
        val delta = (span + 1) * direction.toLong()
        val nextFrom = from.value.plusDays(delta)
        val nextTo = to.value.plusDays(delta)
        val today = clock.today()
        if (nextFrom.isAfter(today)) return
        from.value = nextFrom
        to.value = nextTo.coerceAtMost(today)
        if (to.value.isBefore(from.value)) {
            from.value = to.value.minusDays(span)
        }
        refreshPhoneData()
    }

    fun refreshPhoneData() {
        viewModelScope.launch {
            runCatching {
                profilesRepository.ensureCatalogItems()
                phoneActivitySyncRepository.syncRange(from.value, to.value)
            }
        }
    }

    private data class RangeSpec(
        val frequency: StatsPeriod,
        val from: LocalDate,
        val to: LocalDate,
    )
}
