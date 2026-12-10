package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.ui.components.CelebratedGoal
import com.health.lifeplus.ui.components.completedGoals
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class GoalCelebrateUi(
    val visible: Boolean = false,
    val goals: List<CelebratedGoal> = emptyList(),
)

@HiltViewModel
class GoalCelebrateViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val clock: DeviceClock,
) : ViewModel() {
    private val ui = MutableStateFlow(GoalCelebrateUi())
    private val lock = Mutex()
    private var playJob: Job? = null

    val uiState: StateFlow<GoalCelebrateUi> = ui.asStateFlow()

    /**
     * Plays celebrate only for today's newly completed goals, once per item per day.
     */
    fun considerToday(loading: Boolean, isToday: Boolean, items: List<PresentedItem>, motion: Boolean) {
        if (loading || !isToday) return
        val completed = completedGoals(items)
        if (completed.isEmpty()) return

        viewModelScope.launch {
            lock.withLock {
                if (ui.value.visible) return@withLock
                val dayKey = clock.today().toString()
                val already = preferencesRepository.celebratedGoalIdsFor(dayKey)
                val newly = completed.filter { it.id !in already }
                if (newly.isEmpty()) return@withLock
                preferencesRepository.markGoalsCelebrated(dayKey, newly.map { it.id })
                playJob?.cancel()
                playJob = viewModelScope.launch {
                    ui.value = GoalCelebrateUi(visible = true, goals = newly)
                    // Long enough to read the goal names; a tap closes it sooner (dismiss()).
                    delay(if (motion) 3600L else 3000L)
                    ui.update { it.copy(visible = false, goals = emptyList()) }
                }
            }
        }
    }

    /** Tap on the celebration closes it early. */
    fun dismiss() {
        playJob?.cancel()
        ui.update { it.copy(visible = false, goals = emptyList()) }
    }
}
