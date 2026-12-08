package com.health.lifeplus.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.preferences.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PROFILE_STEP_COUNT = 6

enum class ProfileCreatePhase {
    FORM,
    SAVING,
    SUCCESS,
}

data class OnboardingUiState(
    val step: Int = 0,
    val name: String = "",
    val birthYear: Int? = null,
    val birthMonth: Int? = null,
    val birthDay: Int? = null,
    val gender: String? = null,
    val heightCm: String = "",
    val weightKg: String = "",
    val bloodGroup: String? = null,
    val phase: ProfileCreatePhase = ProfileCreatePhase.FORM,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profilesRepository: ProfilesRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun setName(value: String) = _state.update { it.copy(name = value.take(40)) }

    fun setGender(value: String) = _state.update { it.copy(gender = value) }

    fun setHeight(value: String) = _state.update { it.copy(heightCm = value.filterNumber(5)) }

    fun setWeight(value: String) = _state.update { it.copy(weightKg = value.filterNumber(5)) }

    fun setBlood(value: String) = _state.update { it.copy(bloodGroup = value) }

    fun nudgeBirthYear(direction: Int) = _state.update { state ->
        val base = state.birthYear ?: 2000
        state.copy(birthYear = (base + direction).coerceIn(1920, LocalDate.now().year))
    }

    fun nudgeBirthMonth(direction: Int) = _state.update { state ->
        val base = state.birthMonth ?: 1
        val next = base + direction
        state.copy(birthMonth = ((next - 1).mod(12)) + 1)
    }

    fun nudgeBirthDay(direction: Int) = _state.update { state ->
        val base = state.birthDay ?: 1
        val next = base + direction
        state.copy(birthDay = ((next - 1).mod(31)) + 1)
    }

    fun back() {
        _state.update { state ->
            if (state.phase != ProfileCreatePhase.FORM) state
            else state.copy(step = (state.step - 1).coerceAtLeast(0))
        }
    }

    fun skip() {
        val state = _state.value
        if (state.step == 0 || state.phase != ProfileCreatePhase.FORM) return
        clearCurrentStep()
        advance()
    }

    fun next() {
        val state = _state.value
        if (state.phase != ProfileCreatePhase.FORM) return
        if (state.step == 0 && state.name.isBlank()) return
        advance()
    }

    fun enterDashboard() {
        viewModelScope.launch {
            preferences.setOnboardingComplete(true)
        }
    }

    private fun advance() {
        val state = _state.value
        if (state.step < PROFILE_STEP_COUNT - 1) {
            _state.update { it.copy(step = state.step + 1) }
        } else {
            saveProfile()
        }
    }

    private fun clearCurrentStep() {
        _state.update { state ->
            when (state.step) {
                1 -> state.copy(birthYear = null, birthMonth = null, birthDay = null)
                2 -> state.copy(gender = null)
                3 -> state.copy(heightCm = "")
                4 -> state.copy(weightKg = "")
                5 -> state.copy(bloodGroup = null)
                else -> state
            }
        }
    }

    private fun saveProfile() {
        val snapshot = _state.value
        if (snapshot.name.isBlank() || snapshot.phase == ProfileCreatePhase.SAVING) return
        _state.update { it.copy(phase = ProfileCreatePhase.SAVING) }
        viewModelScope.launch {
            profilesRepository.createProfile(
                name = snapshot.name.trim(),
                gender = snapshot.gender,
                birthDate = snapshot.birthIso(),
                heightCm = snapshot.heightCm.toMeasureOrNull(),
                weightKg = snapshot.weightKg.toMeasureOrNull(),
                bloodGroup = snapshot.bloodGroup,
            )
            _state.update { it.copy(phase = ProfileCreatePhase.SUCCESS) }
        }
    }
}

private fun OnboardingUiState.birthIso(): String? {
    val year = birthYear ?: return null
    val month = birthMonth ?: return null
    val day = birthDay ?: return null
    return runCatching { LocalDate.of(year, month, day.coerceAtMost(LocalDate.of(year, month, 1).lengthOfMonth())) }
        .getOrNull()
        ?.toString()
}

private fun String.toMeasureOrNull(): Double? {
    val parsed = replace(',', '.').toDoubleOrNull() ?: return null
    return parsed.takeIf { it > 0.0 && it < 500.0 }
}

private fun String.filterNumber(max: Int): String {
    val cleaned = buildString {
        var dot = false
        for (ch in this@filterNumber) {
            when {
                ch.isDigit() -> append(ch)
                (ch == '.' || ch == ',') && !dot -> {
                    append('.')
                    dot = true
                }
            }
        }
    }
    return cleaned.take(max)
}
