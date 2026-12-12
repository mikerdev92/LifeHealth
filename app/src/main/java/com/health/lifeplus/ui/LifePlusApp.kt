package com.health.lifeplus.ui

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
import com.health.lifeplus.security.verifyPattern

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