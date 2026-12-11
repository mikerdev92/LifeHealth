package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.CatalogHabit
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.ItemsRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.domain.TrackingCategoryOrder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitsUiState(
    val loading: Boolean = true,
    val habits: List<CatalogHabit> = emptyList(),
    val customGroups: Set<String> = emptySet(),
    val categoryOrder: List<String> = TrackingCategoryOrder,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val profilesRepository: ProfilesRepository,
    private val itemsRepository: ItemsRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {
    val uiState: StateFlow<HabitsUiState> = profilesRepository.activeProfileId
        .flatMapLatest { id ->
            combine(
                repository.observeCatalog(id),
                preferences.observeCustomHabitGroups(id),
                preferences.observeHabitCategoryOrder(id),
            ) { habits, customGroups, categoryOrder ->
                HabitsUiState(
                    loading = false,
                    habits = habits,
                    customGroups = customGroups,
                    categoryOrder = categoryOrder,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    fun addHabitGroup(name: String) {
        viewModelScope.launch {
            preferences.addCustomHabitGroup(name)
        }
    }

    fun deleteHabitGroup(category: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val key = category.trim().lowercase()
            if (key.isEmpty()) return@launch
            val habits = uiState.value.habits.filter { it.category.lowercase() == key }
            if (habits.any { it.builtInKey != null }) return@launch
            val profileId = profilesRepository.ensureActiveProfile()
            habits.forEach { itemsRepository.delete(profileId, it.id) }
            preferences.removeCustomHabitGroup(category)
            preferences.removeCustomHabitGroup(key)
            onDone()
        }
    }

    fun deleteHabit(itemId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val habit = uiState.value.habits.firstOrNull { it.id == itemId } ?: return@launch
            if (habit.builtInKey != null) return@launch
            val profileId = profilesRepository.ensureActiveProfile()
            itemsRepository.delete(profileId, itemId)
            onDone()
        }
    }

    fun moveGroupUp(category: String) = moveGroup(category, towardEarlier = true)

    fun moveGroupDown(category: String) = moveGroup(category, towardEarlier = false)

    fun moveHabitUp(itemId: Long) = moveHabit(itemId, towardEarlier = true)

    fun moveHabitDown(itemId: Long) = moveHabit(itemId, towardEarlier = false)

    /** Saves the full group order after a drag-and-drop. */
    fun reorderGroups(order: List<String>) {
        viewModelScope.launch { preferences.setHabitCategoryOrder(order) }
    }

    /** Saves the full habit order inside one group after a drag-and-drop. */
    fun reorderHabits(orderedIds: List<Long>) {
        viewModelScope.launch {
            val profileId = profilesRepository.ensureActiveProfile()
            itemsRepository.reorderWithinCategory(profileId, orderedIds)
        }
    }

    private fun moveGroup(category: String, towardEarlier: Boolean) {
        viewModelScope.launch {
            val cats = categoriesFor(uiState.value).toMutableList()
            val idx = cats.indexOfFirst { it.equals(category, ignoreCase = true) }
            val target = if (towardEarlier) idx - 1 else idx + 1
            if (idx < 0 || target !in cats.indices) return@launch
            val tmp = cats[idx]
            cats[idx] = cats[target]
            cats[target] = tmp
            preferences.setHabitCategoryOrder(cats)
        }
    }

    private fun moveHabit(itemId: Long, towardEarlier: Boolean) {
        viewModelScope.launch {
            val profileId = profilesRepository.ensureActiveProfile()
            itemsRepository.moveWithinCategory(profileId, itemId, towardEarlier)
        }
    }

    fun canDeleteGroup(category: String, state: HabitsUiState = uiState.value): Boolean {
        val key = category.trim().lowercase()
        val habits = state.habits.filter { it.category.lowercase() == key }
        if (habits.any { it.builtInKey != null }) return false
        val isCustom = state.customGroups.any { it.trim().lowercase() == key }
        return isCustom || (habits.isNotEmpty() && habits.all { it.builtInKey == null })
    }

    /** Only groups that already have habits, plus custom groups the user created. */
    fun categoriesFor(state: HabitsUiState): List<String> {
        val used = state.habits.map { it.category.lowercase() }.toSet()
        val custom = state.customGroups.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val ordered = LinkedHashSet<String>()
        state.categoryOrder.forEach { key ->
            val normalized = key.trim().lowercase()
            if (normalized in used || normalized in custom) ordered += normalized
        }
        TrackingCategoryOrder.forEach { key ->
            if (key in used || key in custom) ordered += key
        }
        custom.forEach { ordered += it }
        used.forEach { ordered += it }
        return ordered.toList()
    }
}
