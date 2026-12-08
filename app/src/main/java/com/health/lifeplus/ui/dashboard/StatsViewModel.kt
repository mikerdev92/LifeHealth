package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.domain.PeriodBundle
import com.health.lifeplus.domain.StatsChartType
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.periodBounds
import com.health.lifeplus.domain.shiftAnchor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class StatsUiState(
    val loading: Boolean = true,
    val period: StatsPeriod = StatsPeriod.WEEK,
    val chartType: StatsChartType = StatsChartType.BAR,
    val from: LocalDate = LocalDate.now(),
    val to: LocalDate = LocalDate.now(),
    val customFrom: LocalDate = LocalDate.now().minusDays(6),
    val customTo: LocalDate = LocalDate.now(),
    val bundle: PeriodBundle? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val period = MutableStateFlow(StatsPeriod.WEEK)
    private val chartType = MutableStateFlow(StatsChartType.BAR)
    private val anchor = MutableStateFlow(clock.today())
    private val customFrom = MutableStateFlow(clock.today().minusDays(6))
    private val customTo = MutableStateFlow(clock.today())

    private val rangeFlow = combine(period, anchor, customFrom, customTo) { p, a, from, to ->
        val bounds = periodBounds(a, p, from, to)
        RangeSpec(p, bounds.first, bounds.second, from, to)
    }

    private val bundleFlow = combine(profilesRepository.activeProfileId, rangeFlow) { id, range ->
        id to range
    }.flatMapLatest { (id, range) ->
        repository.observePeriodStats(id, range.period, range.from, range.to)
    }

    val uiState: StateFlow<StatsUiState> = combine(
        rangeFlow,
        chartType,
        bundleFlow,
    ) { range, chart, bundle ->
        StatsUiState(
            loading = false,
            period = range.period,
            chartType = chart,
            from = range.from,
            to = range.to,
            customFrom = range.customFrom,
            customTo = range.customTo,
            bundle = bundle,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        StatsUiState(
            from = clock.today().minusDays((clock.today().dayOfWeek.value - 1).toLong()),
            to = clock.today().minusDays((clock.today().dayOfWeek.value - 1).toLong()).plusDays(6),
            customFrom = clock.today().minusDays(6),
            customTo = clock.today(),
        ),
    )

    fun setPeriod(value: StatsPeriod) {
        period.value = value
    }

    fun setChartType(value: StatsChartType) {
        chartType.value = value
    }

    fun shiftPeriod(direction: Int) {
        when (period.value) {
            StatsPeriod.CUSTOM -> {
                customFrom.value = customFrom.value.plusDays(direction.toLong() * daysInCustom())
                customTo.value = customTo.value.plusDays(direction.toLong() * daysInCustom())
            }
            else -> anchor.value = shiftAnchor(anchor.value, period.value, direction)
        }
    }

    fun nudgeCustomFrom(direction: Int) {
        val next = customFrom.value.plusDays(direction.toLong())
        customFrom.value = if (next.isAfter(customTo.value)) customTo.value else next
        period.value = StatsPeriod.CUSTOM
    }

    fun nudgeCustomTo(direction: Int) {
        val next = customTo.value.plusDays(direction.toLong())
        customTo.value = if (next.isBefore(customFrom.value)) customFrom.value else next
        period.value = StatsPeriod.CUSTOM
    }

    private fun daysInCustom(): Long {
        val span = java.time.temporal.ChronoUnit.DAYS.between(customFrom.value, customTo.value) + 1
        return span.coerceAtLeast(1)
    }

    private data class RangeSpec(
        val period: StatsPeriod,
        val from: LocalDate,
        val to: LocalDate,
        val customFrom: LocalDate,
        val customTo: LocalDate,
    )
}
