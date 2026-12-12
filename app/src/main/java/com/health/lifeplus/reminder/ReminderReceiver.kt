package com.health.lifeplus.reminder

import android.os.Build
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
        val extraDelivery = intent.getBooleanExtra(EXTRA_SNOOZE, false)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                deliver(context, reminderId, extraDelivery)
            } catch (error: Exception) {
                android.util.Log.w("LifePlusReminder", "Reminder $reminderId delivery failed", error)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun deliver(context: Context, reminderId: Long, extraDelivery: Boolean) {
        val reminder = remindersRepository.get(reminderId) ?: return log(reminderId, "not found")
        if (!reminder.enabled) return log(reminderId, "disabled")
        // The daily alarm always re-arms for its next day first, whatever happens to this one.
        if (!extraDelivery) scheduler.schedule(reminder)
        // Settings of the profile that owns this reminder (each profile has its own).
        val prefs = runCatching { preferences.preferencesForProfile(reminder.profileId) }
            .getOrElse { preferences.preferences.first() }
        if (!extraDelivery && !ReminderDelivery.weekdayAllowed(reminder)) return log(reminderId, "not today")
        // Ask Android directly: the saved copy of this setting can be stale for a profile.
        if (!androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) return log(reminderId, "notifications off")
        if (ReminderDelivery.inQuietHours(prefs)) {
            // Hold it until quiet hours end instead of dropping it.
            scheduler.scheduleOneShot(reminder, ReminderDelivery.quietHoursEndMillis(prefs))
            return log(reminderId, "held for quiet hours")
        }
        if (reminder.itemId != null) {
            val item = database.items().get(reminder.itemId)
            val day = java.time.LocalDate.now().toString()
            val records = database.records().forItemDay(reminder.profileId, day, reminder.itemId)
            if (ReminderDelivery.goalMetSkip(prefs, item, records.map { it.value })) return log(reminderId, "goal already met")
        }
        showNotification(context, reminder, prefs.flagSecure)
        log(reminderId, "shown")
    }

    private fun log(id: Long, what: String) {
        android.util.Log.i("LifePlusReminder", "Reminder $id: $what")
    }

    private fun showNotification(context: Context, reminder: com.health.lifeplus.data.local.ReminderEntity, hideDetails: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context)
        val text = if (hideDetails) com.health.lifeplus.data.text.AppText.string(context, R.string.reminder_generic) else reminder.label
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
        val openApp = PendingIntent.getActivity(
            context,
            (reminder.id * 2 + 200_000).toInt(),
            Intent(context, com.health.lifeplus.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setLargeIcon(android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.ic_app_logo))
            .setContentTitle(com.health.lifeplus.data.text.AppText.string(context, R.string.app_name))
            .setContentText(text)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .addAction(0, com.health.lifeplus.data.text.AppText.string(context, R.string.reminder_action_log), logPending)
            .addAction(0, com.health.lifeplus.data.text.AppText.string(context, R.string.reminder_action_snooze), snoozePending)
            .build()
        manager.notify(notificationId(reminder.id), notification)
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_SNOOZE = "snooze_delivery"

        /** Notification id used for a reminder (so actions can dismiss it). */
        fun notificationId(reminderId: Long): Int = reminderId.toInt()
        /** High importance so reminders pop up on screen. A channel's importance can't be raised
         *  after creation, so this is a new id and the old low-key channel is removed. */
        private const val CHANNEL_ID = "lifeplus_reminders_alert"
        private const val OLD_CHANNEL_ID = "lifeplus_reminders"

        /** Creates the reminders channel up front (same channel showNotification uses). */
        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return // channels exist from Android 8
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(OLD_CHANNEL_ID) != null) {
                manager.deleteNotificationChannel(OLD_CHANNEL_ID)
            }
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    com.health.lifeplus.data.text.AppText.string(context, R.string.me_reminders),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
            )
        }
    }
}