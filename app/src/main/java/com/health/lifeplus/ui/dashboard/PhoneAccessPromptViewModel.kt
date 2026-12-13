package com.health.lifeplus.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.PhoneActivitySyncRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.StepSyncRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PhoneAccessPromptUi(
    val access: PhoneAccessState = PhoneAccessState(),
    val dismissedThisSession: Boolean = false,
) {
    val visible: Boolean
        get() = !dismissedThisSession && (!access.calls || !access.messages || !access.screen)
}

@HiltViewModel
class PhoneAccessPromptViewModel @Inject constructor(
    private val phoneActivitySyncRepository: PhoneActivitySyncRepository,
    private val profilesRepository: ProfilesRepository,
    private val stepSyncRepository: StepSyncRepository,
) : ViewModel() {
    private val access = MutableStateFlow(readAccess())
    private val dismissedThisSession = MutableStateFlow(false)

    val uiState: StateFlow<PhoneAccessPromptUi> = combine(access, dismissedThisSession) { current, dismissed ->
        PhoneAccessPromptUi(access = current, dismissedThisSession = dismissed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhoneAccessPromptUi(access = readAccess()))

    // Home's view model already syncs device data once at start; here only the access flags are read.

    fun refreshAccess() {
        access.value = readAccess()
    }

    fun dismissForSession() {
        dismissedThisSession.value = true
    }

    /** After a permission grant: re-read access, then sync on a worker thread. */
    fun refreshAndSync() {
        viewModelScope.launch(Dispatchers.IO) {
            access.value = readAccess()
            runCatching {
                profilesRepository.ensureCatalogItems()
                stepSyncRepository.syncTodayIfPossible()
                phoneActivitySyncRepository.syncTodayIfPossible()
            }
            access.value = readAccess()
        }
    }

    fun usageAccessSettingsIntent() = phoneActivitySyncRepository.usageAccessSettingsIntent()

    private fun readAccess() = PhoneAccessState(
        calls = phoneActivitySyncRepository.hasCallPermission(),
        messages = phoneActivitySyncRepository.hasSmsPermission(),
        screen = phoneActivitySyncRepository.hasUsageAccess(),
    )
}
