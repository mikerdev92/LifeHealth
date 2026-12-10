package com.health.lifeplus.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.health.lifeplus.R
import com.health.lifeplus.data.RemindersRepository
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.preferences.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var remindersRepository: RemindersRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var preferences: PreferencesRepository
    @Inject lateinit var database: LifePlusDatabase

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val reminder = remindersRepository.get(reminderId) ?: return@launch
                val prefs = preferences.preferences.first()
                if (!ReminderDelivery.weekdayAllowed(reminder)) {
                    scheduler.schedule(reminder)
                    return@launch
                }
                if (!prefs.notificationsEnabled) {
                    scheduler.schedule(reminder)
                    return@launch
                }
                if (ReminderDelivery.inQuietHours(prefs) && !intent.getBooleanExtra(EXTRA_SNOOZE, false)) {
                    scheduler.scheduleSnooze(reminder, prefs.reminderSnoozeMinutes)
                    return@launch
                }
                val item = reminder.itemId?.let { database.items().get(it) }
                if (reminder.itemId != null) {
                    val day = java.time.LocalDate.now().toString()
                    val records = database.records().forItemDay(reminder.profileId, day, reminder.itemId)
                    if (ReminderDelivery.goalMetSkip(prefs, item, records.map { it.value })) {
                        scheduler.schedule(reminder)
                        return@launch
                    }
                }
                showNotification(context, reminder, prefs.flagSecure)
                if (!intent.getBooleanExtra(EXTRA_SNOOZE, false)) {
                    scheduler.schedule(reminder)
                }
            }
            pending.finish()
        }
    }

    private fun showNotification(context: Context, reminder: com.health.lifeplus.data.local.ReminderEntity, hideDetails: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.me_reminders),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val text = if (hideDetails) context.getString(R.string.reminder_generic) else reminder.label
        val logIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_LOG
            putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_SNOOZE
            putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val logPending = PendingIntent.getBroadcast(
            context,
            (reminder.id * 2).toInt(),
            logIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozePending = PendingIntent.getBroadcast(
            context,
            (reminder.id * 2 + 1).toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.reminder_action_log), logPending)
            .addAction(0, context.getString(R.string.reminder_action_snooze), snoozePending)
            .build()
        manager.notify(reminder.id.toInt(), notification)
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_SNOOZE = "snooze_delivery"
        private const val CHANNEL_ID = "lifeplus_reminders"

        /** Creates the reminders channel up front (same channel showNotification uses). */
        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.me_reminders),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }
    }
}