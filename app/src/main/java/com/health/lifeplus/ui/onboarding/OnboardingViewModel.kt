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

    /** After the first profile: pick glass / animation level from the device check. */
    EFFECTS,
}

data class OnboardingUiState(
    val step: Int = 0,
    val name: String = "",
    val birthYear: Int? = null,
    val birthMonth: Int? = null,
    val birthDay: Int? = null,
    val gender: String? = null,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val bloodGroup: String? = null,
    val phase: ProfileCreatePhase = ProfileCreatePhase.FORM,
) {
    val canContinue: Boolean
        get() = when (step) {
            0 -> name.isNotBlank()
            1 -> birthYear != null && birthMonth != null && birthDay != null
            2 -> !gender.isNullOrBlank()
            3 -> heightCm != null
            4 -> weightKg != null
            5 -> !bloodGroup.isNullOrBlank()
            else -> false
        }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profilesRepository: ProfilesRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun setName(value: String) = _state.update { it.copy(name = value.take(40)) }

    fun setGender(value: String) = _state.update { it.copy(gender = value) }

    fun setBlood(value: String) = _state.update { it.copy(bloodGroup = value) }

    fun setBirthYear(value: Int) = _state.update {
        it.copy(birthYear = value.coerceIn(BIRTH_YEAR_MIN, BIRTH_YEAR_MAX))
    }

    fun setBirthMonth(value: Int) = _state.update {
        it.copy(birthMonth = value.coerceIn(1, 12))
    }

    fun setBirthDay(value: Int) = _state.update {
        it.copy(birthDay = value.coerceIn(1, 31))
    }

    fun setHeightCm(value: Int) = _state.update {
        it.copy(heightCm = value.coerceIn(HEIGHT_MIN, HEIGHT_MAX))
    }

    fun setWeightKg(value: Int) = _state.update {
        it.copy(weightKg = value.coerceIn(WEIGHT_MIN, WEIGHT_MAX))
    }

    fun ensureStepDefaults() {
        when (_state.value.step) {
            1 -> _state.update {
                it.copy(
                    birthYear = it.birthYear ?: 2000,
                    birthMonth = it.birthMonth ?: 1,
                    birthDay = it.birthDay ?: 1,
                )
            }
            3 -> _state.update { it.copy(heightCm = it.heightCm ?: 170) }
            4 -> _state.update { it.copy(weightKg = it.weightKg ?: 60) }
        }
    }

    fun back() {
        _state.update { state ->
            if (state.phase != ProfileCreatePhase.FORM) state
            else state.copy(step = (state.step - 1).coerceAtLeast(0))
        }
    }

    fun next() {
        val state = _state.value
        if (state.phase != ProfileCreatePhase.FORM || !state.canContinue) return
        if (state.step in listOf(1, 3, 4)) ensureStepDefaults()
        if (state.step < PROFILE_STEP_COUNT - 1) {
            _state.update { it.copy(step = state.step + 1) }
        } else {
            saveProfile()
        }
    }

    fun showEffectsSetup() = _state.update { it.copy(phase = ProfileCreatePhase.EFFECTS) }

    fun enterDashboard(effects: com.health.lifeplus.domain.EffectsLevel? = null) {
        viewModelScope.launch {
            if (effects != null) preferences.setEffectsLevel(effects)
            preferences.setOnboardingComplete(true)
        }
    }

    private fun saveProfile() {
        val snapshot = _state.value
        if (!snapshot.canContinue || snapshot.phase == ProfileCreatePhase.SAVING) return
        _state.update { it.copy(phase = ProfileCreatePhase.SAVING) }
        viewModelScope.launch {
            profilesRepository.createProfile(
                name = snapshot.name.trim(),
                gender = snapshot.gender,
                birthDate = snapshot.birthIso(),
                heightCm = snapshot.heightCm?.toDouble(),
                weightKg = snapshot.weightKg?.toDouble(),
                bloodGroup = snapshot.bloodGroup,
            )
            _state.update { it.copy(phase = ProfileCreatePhase.SUCCESS) }
        }
    }

    companion object {
        const val BIRTH_YEAR_MIN = 1920
        val BIRTH_YEAR_MAX: Int get() = LocalDate.now().year
        const val HEIGHT_MIN = 100
        const val HEIGHT_MAX = 230
        const val WEIGHT_MIN = 30
        const val WEIGHT_MAX = 200
    }
}

private fun OnboardingUiState.birthIso(): String? {
    val year = birthYear ?: return null
    val month = birthMonth ?: return null
    val day = birthDay ?: return null
    return runCatching {
        LocalDate.of(year, month, day.coerceAtMost(LocalDate.of(year, month, 1).lengthOfMonth()))
    }.getOrNull()?.toString()
}
