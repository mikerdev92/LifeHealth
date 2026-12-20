package com.health.lifeplus

import android.app.Application
import android.content.res.Configuration
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.widget.WidgetClock
import com.health.lifeplus.widget.WidgetLiveRefresh
import com.health.lifeplus.widget.WidgetPickerPreview
import com.health.lifeplus.work.WorkScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class LifePlusApplication : Application() {
    @Inject lateinit var widgetLiveRefresh: WidgetLiveRefresh
    @Inject lateinit var languageRepository: com.health.lifeplus.data.text.LanguageRepository
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var remindersRepository: com.health.lifeplus.data.RemindersRepository
    @Inject lateinit var reminderScheduler: com.health.lifeplus.reminder.ReminderScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        languageRepository.refresh()
    }

    override fun onCreate() {
        super.onCreate()
        // Screens, widgets and notifications all need the chosen language before they draw.
        languageRepository.start()
        WorkScheduler.schedule(this)
        widgetLiveRefresh.start()
        WidgetClock.schedule(this)
        appScope.launch {
            preferencesRepository.migrateLegacyGlobalSettingsIfNeeded()
            runCatching { WidgetPickerPreview.publish(this@LifePlusApplication) }
            // Safety net: alarms can be dropped (force-stop, some launchers/OEMs).
            // Re-arming is idempotent and cheap: one alarm per reminder.
            runCatching {
                com.health.lifeplus.reminder.ReminderReceiver.ensureChannel(this@LifePlusApplication)
                reminderScheduler.rescheduleAll(remindersRepository.all())
            }
        }
    }
}