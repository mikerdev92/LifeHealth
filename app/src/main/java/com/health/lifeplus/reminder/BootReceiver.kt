package com.health.lifeplus.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.health.lifeplus.data.RemindersRepository
import com.health.lifeplus.widget.WidgetClock
import com.health.lifeplus.widget.refreshLifePlusWidgets
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var remindersRepository: RemindersRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var preferencesRepository: com.health.lifeplus.data.preferences.PreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                // Widget privacy: any temporary widget unlock ends at reboot.
                preferencesRepository.setWidgetUnlockUntil(0L)
                scheduler.rescheduleAll(remindersRepository.allEnabled())
                WidgetClock.schedule(appContext)
                refreshLifePlusWidgets(appContext)
            }
            pending.finish()
        }
    }
}