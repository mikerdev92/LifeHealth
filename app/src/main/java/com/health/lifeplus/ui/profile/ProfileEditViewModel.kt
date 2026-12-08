package com.health.lifeplus.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.ui.onboarding.OnboardingUiState
import com.health.lifeplus.ui.onboarding.OnboardingViewModel
import com.health.lifeplus.ui.onboarding.PROFILE_STEP_COUNT
import com.health.lifeplus.ui.onboarding.ProfileCreatePhase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    private val profilesRepository: ProfilesRepository,
) : ViewModel() {
    private var entity: ProfileEntity? = null
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val id = profilesRepository.ensureActiveProfile()
            val profile = profilesRepository.observeProfiles().first().firstOrNull { it.id == id }
                ?: return@launch
            entity = profile
            val birth = profile.birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            _state.value = OnboardingUiState(
                step = 0,
                name = profile.name,
                birthYear = birth?.year,
                birthMonth = birth?.monthValue,
                birthDay = birth?.dayOfMonth,
                gender = profile.gender,
                heightCm = profile.heightCm?.toInt(),
                weightKg = profile.weightKg?.toInt(),
                bloodGroup = profile.bloodGroup,
                phase = ProfileCreatePhase.FORM,
            )
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value.take(40)) }
    fun setGender(value: String) = _state.update { it.copy(gender = value) }
    fun setBlood(value: String) = _state.update { it.copy(bloodGroup = value) }
    fun setBirthYear(value: Int) = _state.update {
        it.copy(birthYear = value.coerceIn(OnboardingViewModel.BIRTH_YEAR_MIN, OnboardingViewModel.BIRTH_YEAR_MAX))
    }
    fun setBirthMonth(value: Int) = _state.update { it.copy(birthMonth = value.coerceIn(1, 12)) }
    fun setBirthDay(value: Int) = _state.update { it.copy(birthDay = value.coerceIn(1, 31)) }
    fun setHeightCm(value: Int) = _state.update {
        it.copy(heightCm = value.coerceIn(OnboardingViewModel.HEIGHT_MIN, OnboardingViewModel.HEIGHT_MAX))
    }
    fun setWeightKg(value: Int) = _state.update {
        it.copy(weightKg = value.coerceIn(OnboardingViewModel.WEIGHT_MIN, OnboardingViewModel.WEIGHT_MAX))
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

    fun next(onDone: () -> Unit) {
        val state = _state.value
        if (state.phase != ProfileCreatePhase.FORM || !state.canContinue) return
        if (state.step in listOf(1, 3, 4)) ensureStepDefaults()
        if (state.step < PROFILE_STEP_COUNT - 1) {
            _state.update { it.copy(step = state.step + 1) }
        } else {
            save(onDone)
        }
    }

    private fun save(onDone: () -> Unit) {
        val snapshot = _state.value
        val base = entity ?: return
        if (!snapshot.canContinue || snapshot.phase == ProfileCreatePhase.SAVING) return
        _state.update { it.copy(phase = ProfileCreatePhase.SAVING) }
        viewModelScope.launch {
            profilesRepository.updateProfile(
                base.copy(
                    name = snapshot.name.trim().ifEmpty { base.name },
                    gender = snapshot.gender,
                    birthDate = snapshot.birthIso(),
                    heightCm = snapshot.heightCm?.toDouble(),
                    weightKg = snapshot.weightKg?.toDouble(),
                    bloodGroup = snapshot.bloodGroup,
                ),
            )
            _state.update { it.copy(phase = ProfileCreatePhase.FORM, step = 0) }
            onDone()
        }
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
