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

private val RESCHEDULE_ACTIONS = setOf(
    Intent.ACTION_BOOT_COMPLETED,
    Intent.ACTION_MY_PACKAGE_REPLACED,
    Intent.ACTION_TIME_CHANGED,
    Intent.ACTION_TIMEZONE_CHANGED,
    "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
)

/** Re-arms reminder alarms after reboot, app update, clock/zone change or exact-alarm grant. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var remindersRepository: RemindersRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var preferencesRepository: com.health.lifeplus.data.preferences.PreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in RESCHEDULE_ACTIONS) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == Intent.ACTION_BOOT_COMPLETED) {
                    // Widget privacy: any temporary widget unlock ends at reboot.
                    preferencesRepository.setWidgetUnlockUntil(0L)
                }
                // Alarms are lost on reboot/update and must follow clock or zone changes.
                scheduler.rescheduleAll(remindersRepository.all())
                WidgetClock.schedule(appContext)
                refreshLifePlusWidgets(appContext)
            } catch (error: Exception) {
                android.util.Log.w("LifePlusReminder", "Reschedule after $action failed", error)
            } finally {
                pending.finish()
            }
        }
    }
}