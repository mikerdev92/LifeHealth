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
import com.health.lifeplus.domain.groupByTrackingCategory
import com.health.lifeplus.domain.model.GoalType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
    /** Category keys that have habits with goals, in display order (for the chips). */
    val categories: List<String> = emptyList(),
    val selectedCategory: String = STATS_CATEGORY_ALL,
    /** Habits matching the category; cards beyond those loaded come in as you scroll. */
    val totalCards: Int = 0,
    /** A page has been requested and its data is still loading. */
    val loadingMore: Boolean = false,
) {
    val hasMore: Boolean get() = (bundle?.items?.size ?: 0) < totalCards
}

const val STATS_CATEGORY_ALL = "all"

/** Habit cards loaded per page on the Stats screen. */
const val STATS_PAGE_SIZE = 4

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

    private val category = MutableStateFlow(STATS_CATEGORY_ALL)
    private val visibleCount = MutableStateFlow(STATS_PAGE_SIZE)

    private val categoryOrderFlow = profilesRepository.activeProfileId
        .flatMapLatest { preferences.observeHabitCategoryOrder(it) }

    /** Habits with goals grouped in the user's category order (no record data yet). */
    private val groupsFlow = combine(
        profilesRepository.activeProfileId.flatMapLatest { repository.observeStatsItems(it) },
        categoryOrderFlow,
    ) { items, order ->
        val withGoals = items.filter { it.goal != null && it.goalType != GoalType.NONE }
        groupByTrackingCategory(withGoals, { it.category }, order)
    }

    /** Every card for the selected category, in display order. */
    private val cardsFlow = combine(groupsFlow, category) { groups, selected ->
        val match = groups.firstOrNull { it.first == selected }
        if (selected == STATS_CATEGORY_ALL || match == null) groups.flatMap { it.second } else match.second
    }

    /** Only the cards the user has scrolled to; their data is all that is loaded. */
    private val pageFlow = combine(cardsFlow, visibleCount) { cards, count -> cards.take(count) }
        .distinctUntilChanged()

    private val bundleFlow = combine(profilesRepository.activeProfileId, rangeFlow, pageFlow) { id, range, page ->
        Triple(id, range, page)
    }.flatMapLatest { (id, range, page) ->
        repository.observePeriodStatsFor(id, page, range.from, range.to)
    }

    val uiState: StateFlow<StatsUiState> = combine(
        combine(rangeFlow, chartType, categoryOrderFlow, ::Triple),
        combine(groupsFlow, category, cardsFlow, ::Triple),
        pageFlow,
        bundleFlow,
    ) { (range, chart, categoryOrder), (groups, selected, cards), page, bundle ->
        val loaded = bundle.items.map { it.item.id }
        StatsUiState(
            loading = false,
            frequency = range.frequency,
            chartType = chart,
            from = range.from,
            to = range.to,
            today = clock.today(),
            bundle = bundle,
            categoryOrder = categoryOrder,
            categories = groups.map { it.first },
            selectedCategory = if (groups.any { it.first == selected }) selected else STATS_CATEGORY_ALL,
            totalCards = cards.size,
            loadingMore = loaded != page.map { it.id },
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

    /** Called when the list nears its end: fetch and draw the next page of cards. */
    fun loadMore() {
        val state = uiState.value
        if (!state.hasMore || state.loadingMore) return
        visibleCount.value = (state.bundle?.items?.size ?: 0) + STATS_PAGE_SIZE
    }

    fun setCategory(key: String) {
        if (category.value == key) return
        category.value = key
        resetPaging()
    }

    private fun resetPaging() {
        visibleCount.value = STATS_PAGE_SIZE
    }

    init {
        refreshPhoneData()
    }

    fun setFrequency(value: StatsPeriod) {
        if (value == StatsPeriod.CUSTOM) return
        frequency.value = value
        resetPaging()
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
        resetPaging()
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
        resetPaging()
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
