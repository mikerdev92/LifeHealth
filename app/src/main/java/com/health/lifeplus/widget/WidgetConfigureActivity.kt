package com.health.lifeplus.widget

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.ui.components.GlassBackdropHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.data.text.applyAppLanguage
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.SunsetSky
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusTheme
import com.health.lifeplus.ui.theme.LifePlusType
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class WidgetConfigureActivity : ComponentActivity() {
    @Inject lateinit var widgetRepository: WidgetRepository
    @Inject lateinit var preferencesRepository: com.health.lifeplus.data.preferences.PreferencesRepository
    @Inject lateinit var deviceProfiler: com.health.lifeplus.data.DeviceProfiler

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyAppLanguage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        setResult(RESULT_CANCELED)
        setContent {
            com.health.lifeplus.data.text.ProvideAppLocale {
                val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(null)
                LifePlusTheme(effects = deviceProfiler.effectiveLevel(prefs?.effectsLevel)) {
                LaunchedEffect(appWidgetId) {
                    withContext(Dispatchers.IO) {
                        widgetRepository.provisionInstanceForWidget(appWidgetId)
                        refreshLifePlusWidgets(this@WidgetConfigureActivity)
                        runCatching { WidgetPickerPreview.publish(this@WidgetConfigureActivity) }
                    }
                    setResult(
                        RESULT_OK,
                        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                    )
                    finish()
                }
                GlassBackdropHost(Modifier.fillMaxSize(), background = { SunsetSky(it) }) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier
                                .glassSurface(22.dp)
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LifeText(stringResource(R.string.widget_configure_title), LifePlusType.title)
                            LifeText(
                                stringResource(R.string.widget_configure_body),
                                LifePlusType.body,
                                muted = true,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            } }
        }
    }
}