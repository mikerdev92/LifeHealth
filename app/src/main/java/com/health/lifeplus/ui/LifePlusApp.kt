package com.health.lifeplus.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.health.lifeplus.widget.refreshLifePlusWidgets
import com.health.lifeplus.work.WorkScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val profilesRepository: ProfilesRepository,
    private val pinManager: PinManager,
) : ViewModel() {
    private val _prefs = MutableStateFlow(UserPreferences())
    val prefs: StateFlow<UserPreferences> = _prefs.asStateFlow()

    private val _lockRequired = MutableStateFlow(false)
    val lockRequired: StateFlow<Boolean> = _lockRequired.asStateFlow()
    private val _prefsReady = MutableStateFlow(false)
    val prefsReady: StateFlow<Boolean> = _prefsReady.asStateFlow()
    private var backgroundedAtMillis: Long = 0L

    init {
        viewModelScope.launch { profilesRepository.pruneRetiredBuiltIns() }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { user ->
                _prefs.value = user
                _prefsReady.value = true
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
            preferencesRepository.setWidgetUnlockUntil(now + widgetMs)
            refreshLifePlusWidgets(appContext)
            WorkScheduler.scheduleWidgetRelock(appContext, widgetMs)
            _lockRequired.value = false
        }
    }

    fun onAppBackground() {
        backgroundedAtMillis = System.currentTimeMillis()
    }

    fun onAppForeground() {
        viewModelScope.launch {
            val latest = preferencesRepository.preferences.first()
            if (!latest.hasAppLock() || latest.autoLockTimeoutMinutes <= 0) return@launch
            val leftAt = backgroundedAtMillis
            if (leftAt <= 0L) return@launch
            val elapsed = System.currentTimeMillis() - leftAt
            if (elapsed >= latest.autoLockTimeoutMinutes * 60_000L) {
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
    val prefsReady by viewModel.prefsReady.collectAsStateWithLifecycle()
    var splashDone by rememberSaveable { mutableStateOf(false) }
    var shellUnlocked by remember { mutableStateOf(false) }
    // With no password the app is open. Setting (or switching) a password while the app is
    // open keeps it open: the lock only applies on the next launch or after auto-lock.
    LaunchedEffect(prefsReady, prefs.pinHash, prefs.patternHash) {
        if (prefsReady && !prefs.hasAppLock()) shellUnlocked = true
    }
    val needsLock = prefsReady && prefs.hasAppLock() && (lockRequired || !shellUnlocked)
    if (!splashDone || !prefsReady) {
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