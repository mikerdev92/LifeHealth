package com.health.lifeplus.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.health.lifeplus.data.DashboardRepository
import com.health.lifeplus.data.DeviceClock
import com.health.lifeplus.data.RemindersRepository
import com.health.lifeplus.data.preferences.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var remindersRepository: RemindersRepository
    @Inject lateinit var dashboardRepository: DashboardRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var preferences: PreferencesRepository
    @Inject lateinit var clock: DeviceClock

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) {
            pending.finish()
            return
        }
        // The user acted on the notification: take it off the screen.
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager)
            .cancel(ReminderReceiver.notificationId(reminderId))
        when (intent.action) {
            ACTION_LOG -> CoroutineScope(Dispatchers.IO).launch {
                try {
                    val reminder = remindersRepository.get(reminderId) ?: return@launch
                    val itemId = reminder.itemId ?: return@launch
                    dashboardRepository.applyStep(reminder.profileId, itemId, clock.today(), 1)
                    com.health.lifeplus.widget.refreshLifePlusWidgets(context.applicationContext)
                } catch (error: Exception) {
                    android.util.Log.w("LifePlusReminder", "Reminder action failed", error)
                } finally {
                    pending.finish()
                }
            }
            ACTION_SNOOZE -> CoroutineScope(Dispatchers.IO).launch {
                try {
                    val reminder = remindersRepository.get(reminderId) ?: return@launch
                    val mins = runCatching { preferences.preferencesForProfile(reminder.profileId) }
                        .getOrElse { preferences.preferences.first() }
                        .reminderSnoozeMinutes
                    scheduler.scheduleSnooze(reminder, mins)
                } catch (error: Exception) {
                    android.util.Log.w("LifePlusReminder", "Reminder action failed", error)
                } finally {
                    pending.finish()
                }
            }
            else -> pending.finish()
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val ACTION_LOG = "com.health.lifeplus.reminder.LOG"
        const val ACTION_SNOOZE = "com.health.lifeplus.reminder.SNOOZE"
    }
}