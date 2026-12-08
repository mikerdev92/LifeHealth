package com.health.lifeplus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.ui.lock.LockScreen
import com.health.lifeplus.ui.onboarding.OnboardingRoute
import com.health.lifeplus.ui.splash.SplashScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.security.PinManager
import com.health.lifeplus.security.verifyPattern
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val profilesRepository: ProfilesRepository,
    private val pinManager: PinManager,
) : ViewModel() {
    val prefs: StateFlow<UserPreferences> =
        preferencesRepository.preferences.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _lockRequired = MutableStateFlow(false)
    val lockRequired: StateFlow<Boolean> = _lockRequired.asStateFlow()

    init {
        viewModelScope.launch {
            profilesRepository.pruneRetiredBuiltIns()
            preferencesRepository.preferences.collectLatest { user ->
                if (user.onboardingComplete) {
                    profilesRepository.ensureActiveProfile()
                }
            }
        }
    }

    fun verifyPin(pin: String, stored: String): Boolean = pinManager.verifyPin(pin, stored)

    fun verifyPattern(dots: List<Int>, stored: String): Boolean = pinManager.verifyPattern(dots, stored)

    fun onUnlocked() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val latest = preferencesRepository.preferences.first()
            preferencesRepository.touchUnlocked(now)
            val widgetMs = latest.widgetUnlockDurationMinutes.coerceAtLeast(1) * 60_000L
            preferencesRepository.extendWidgetUnlock(widgetMs, now)
            _lockRequired.value = false
        }
    }

    fun onAppBackground() {
        viewModelScope.launch {
            val latest = preferencesRepository.preferences.first()
            if (latest.hasAppLock() && latest.shouldAutoLock()) {
                _lockRequired.value = true
            }
        }
    }
}

@Composable
fun LifePlusApp(
    viewModel: AppViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val lockRequired by viewModel.lockRequired.collectAsStateWithLifecycle()
    var splashDone by rememberSaveable { mutableStateOf(false) }
    var shellUnlocked by rememberSaveable { mutableStateOf(!prefs.hasAppLock()) }
    val needsLock = prefs.hasAppLock() && (lockRequired || !shellUnlocked)
    if (!splashDone) {
        SplashScreen(onFinished = { splashDone = true })
        return
    }
    when {
        !prefs.onboardingComplete -> OnboardingRoute(onFinished = { })
        needsLock -> {
            LockScreen(
                lockKind = prefs.lockCredentialKind,
                pinEnabled = prefs.pinHash != null,
                patternEnabled = prefs.patternHash != null,
                onPinEntered = { pin ->
                    prefs.pinHash?.let { viewModel.verifyPin(pin, it) } == true
                },
                onPatternEntered = { dots ->
                    prefs.patternHash?.let { viewModel.verifyPattern(dots, it) } == true
                },
                onUnlocked = {
                    shellUnlocked = true
                    viewModel.onUnlocked()
                },
            )
        }
        else -> LifePlusNavHost()
    }
}