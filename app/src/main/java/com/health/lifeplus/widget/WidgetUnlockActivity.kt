package com.health.lifeplus.widget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.data.text.applyAppLanguage
import com.health.lifeplus.security.PinManager
import com.health.lifeplus.security.verifyPattern
import com.health.lifeplus.ui.lock.LockScreen
import com.health.lifeplus.ui.theme.LifePlusTheme
import com.health.lifeplus.work.WorkScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Secure unlock screen opened by tapping a locked home widget (requirement §14, Widget Privacy).
 *
 * It runs in its own task and never opens the app dashboard: after PIN, pattern or the
 * phone's own fingerprint / face unlock it grants temporary widget access (default 2 minutes), repaints the widgets
 * with real values and closes, so the user lands back on the Home screen.
 */
@AndroidEntryPoint
class WidgetUnlockActivity : FragmentActivity() {
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var deviceProfiler: com.health.lifeplus.data.DeviceProfiler
    @Inject lateinit var pinManager: PinManager

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyAppLanguage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the PIN pad out of screenshots and the recent-apps preview.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        lifecycleScope.launch {
            val prefs = preferencesRepository.preferences.first()
            if (!prefs.hasAppLock() || prefs.widgetUnlocked()) {
                // Nothing to unlock (no credential set, or still inside the unlock window).
                grantAndClose(prefs)
                return@launch
            }
            showLock(prefs)
        }
    }

    private fun showLock(loaded: UserPreferences) {
        setContent {
            // Start from the already-loaded settings so the pattern pad (or PIN pad) shows at once.
            val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(loaded)
            com.health.lifeplus.data.text.ProvideAppLocale { LifePlusTheme(
                palette = prefs.palette,
                themeMode = prefs.themeMode,
                environment = prefs.environment,
                effects = prefs.effectsLevel ?: deviceProfiler.quickRecommendation().level,
            ) {
                LockScreen(
                    lockKind = prefs.lockCredentialKind,
                    pinEnabled = prefs.pinHash != null,
                    patternEnabled = prefs.patternHash != null,
                    onPinEntered = { pin -> prefs.pinHash?.let { pinManager.verifyPin(pin, it) } == true },
                    onPatternEntered = { dots -> prefs.patternHash?.let { pinManager.verifyPattern(dots, it) } == true },
                    onUnlocked = { lifecycleScope.launch { grantAndClose(preferencesRepository.preferences.first()) } },
                )
            } }
        }
    }

    private suspend fun grantAndClose(prefs: UserPreferences) {
        if (prefs.hasAppLock()) {
            val windowMs = prefs.widgetUnlockDurationMinutes.coerceAtLeast(1) * 60_000L
            preferencesRepository.setWidgetUnlockUntil(System.currentTimeMillis() + windowMs)
            WorkScheduler.scheduleWidgetRelock(applicationContext, windowMs)
        }
        refreshLifePlusWidgetsNow(applicationContext)
        finishAndRemoveTask()
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, WidgetUnlockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
    }
}
