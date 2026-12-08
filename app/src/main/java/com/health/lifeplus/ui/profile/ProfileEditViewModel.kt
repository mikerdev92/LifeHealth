package com.health.lifeplus.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.preferences.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ProfileEditUiState(
    val loading: Boolean = true,
    val name: String = "",
    val gender: String = "",
    val birthDate: String = "",
    val heightCm: String = "",
    val weightKg: String = "",
    val bloodGroup: String = "",
    val metric: Boolean = true,
)

@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    private val profilesRepository: ProfilesRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {
    private var entity: ProfileEntity? = null
    private val _state = MutableStateFlow(ProfileEditUiState())
    val state: StateFlow<ProfileEditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val id = profilesRepository.ensureActiveProfile()
            val profile = profilesRepository.observeProfiles().first().firstOrNull { it.id == id }
            if (profile == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            entity = profile
            val metric = preferences.preferences.first().metricUnits
            _state.update {
                ProfileEditUiState(
                    loading = false,
                    name = profile.name,
                    gender = profile.gender ?: "",
                    birthDate = profile.birthDate ?: "",
                    heightCm = profile.heightCm?.toString() ?: "",
                    weightKg = profile.weightKg?.toString() ?: "",
                    bloodGroup = profile.bloodGroup ?: "",
                    metric = metric,
                )
            }
        }
    }

    fun setName(v: String) = _state.update { it.copy(name = v) }
    fun setGender(v: String) = _state.update { it.copy(gender = v) }
    fun setBirthDate(v: String) = _state.update { it.copy(birthDate = v) }
    fun setHeight(v: String) = _state.update { it.copy(heightCm = v) }
    fun setWeight(v: String) = _state.update { it.copy(weightKg = v) }
    fun setBlood(v: String) = _state.update { it.copy(bloodGroup = v) }
    fun setMetric(v: Boolean) = _state.update { it.copy(metric = v) }

    fun save(onDone: () -> Unit) {
        viewModelScope.launch {
            val base = entity ?: return@launch
            val updated = base.copy(
                name = _state.value.name.trim().ifEmpty { base.name },
                gender = _state.value.gender.ifBlank { null },
                birthDate = _state.value.birthDate.ifBlank { null },
                heightCm = _state.value.heightCm.toDoubleOrNull(),
                weightKg = _state.value.weightKg.toDoubleOrNull(),
                bloodGroup = _state.value.bloodGroup.ifBlank { null },
                metric = _state.value.metric,
            )
            profilesRepository.updateProfile(updated)
            preferences.setMetricUnits(_state.value.metric)
            onDone()
        }
    }

}