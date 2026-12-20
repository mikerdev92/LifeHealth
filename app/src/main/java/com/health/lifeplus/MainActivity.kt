package com.health.lifeplus

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.data.text.AppText
import com.health.lifeplus.data.text.LanguageRepository
import com.health.lifeplus.data.text.ProvideAppLocale
import com.health.lifeplus.data.text.applyAppLanguage
import androidx.compose.runtime.LaunchedEffect
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.ui.AppViewModel
import com.health.lifeplus.ui.LifePlusApp
import com.health.lifeplus.ui.theme.LifePlusTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var languageRepository: LanguageRepository
    @Inject lateinit var deviceProfiler: com.health.lifeplus.data.DeviceProfiler
    private var shownLanguage: String? = null
    private val appViewModel: AppViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        shownLanguage = AppText.current.lang
        applyAppLanguage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(UserPreferences())
            DisposableEffect(lifecycle) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> appViewModel.onAppBackground()
                        Lifecycle.Event.ON_START -> {
                            appViewModel.onAppForeground()
                            languageRepository.refresh()
                        }
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }
            if (prefs.flagSecure) {
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            // Switching language rebuilds the screen with that language's resources.
            val language by AppText.state.collectAsStateWithLifecycle()
            LaunchedEffect(language.lang) {
                if (shownLanguage != language.lang) recreate()
            }
            ProvideAppLocale {
                LifePlusTheme(
                    palette = prefs.palette,
                    themeMode = prefs.themeMode,
                    environment = prefs.environment,
                    ambientEffect = prefs.ambientEffect,
                    // Until the user picks a level, the device's own recommendation applies; a choice
                    // above what the device can run is lowered to it.
                    effects = deviceProfiler.effectiveLevel(prefs.effectsLevel),
                ) {
                    LifePlusApp(viewModel = appViewModel)
                }
            }
        }
    }
}