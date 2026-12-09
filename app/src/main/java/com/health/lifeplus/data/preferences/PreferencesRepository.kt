package com.health.lifeplus.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lifeplus_prefs")

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val OnboardingComplete = booleanPreferencesKey("onboarding_complete")
        val ActiveProfileId = longPreferencesKey("active_profile_id")
        val Palette = stringPreferencesKey("palette")
        val ThemeMode = stringPreferencesKey("theme_mode")
        val MetricUnits = booleanPreferencesKey("metric_units")
        val PinHash = stringPreferencesKey("pin_hash")
        val PatternHash = stringPreferencesKey("pattern_hash")
        val LockCredentialKind = stringPreferencesKey("lock_credential_kind")
        val WidgetUnlockDurationMin = intPreferencesKey("widget_unlock_duration_min")
        val FlagSecure = booleanPreferencesKey("flag_secure")
        val WidgetUnlockUntil = longPreferencesKey("widget_unlock_until")
        val AutoLockTimeout = intPreferencesKey("auto_lock_timeout_min")
        val QuietHoursEnabled = booleanPreferencesKey("quiet_hours_enabled")
        val QuietHoursStart = intPreferencesKey("quiet_hours_start_min")
        val QuietHoursEnd = intPreferencesKey("quiet_hours_end_min")
        val SkipReminderGoalMet = booleanPreferencesKey("skip_reminder_goal_met")
        val ReminderSnoozeMin = intPreferencesKey("reminder_snooze_min")
        val StepSyncEnabled = booleanPreferencesKey("step_sync_enabled")
        val UsageStatsSyncEnabled = booleanPreferencesKey("usage_stats_sync_enabled")
        val CelebratedGoals = stringSetPreferencesKey("celebrated_goals")
        val LastUnlocked = longPreferencesKey("last_unlocked_epoch")
        val CustomHabitGroups = stringSetPreferencesKey("custom_habit_groups")
        val HabitCategoryOrder = stringPreferencesKey("habit_category_order")
        val Environment = stringPreferencesKey("app_environment")
        val CallAccessEnabled = booleanPreferencesKey("call_access_enabled")
        val MessageAccessEnabled = booleanPreferencesKey("message_access_enabled")
        val NotificationsEnabled = booleanPreferencesKey("notifications_enabled")
    }

    fun observeCustomHabitGroups(): Flow<Set<String>> =
        context.dataStore.data.map { it[Keys.CustomHabitGroups].orEmpty() }

    fun observeHabitCategoryOrder(): Flow<List<String>> =
        context.dataStore.data.map { prefs ->
            parseCategoryOrder(prefs[Keys.HabitCategoryOrder])
        }

    suspend fun setHabitCategoryOrder(order: List<String>) {
        val cleaned = order.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        context.dataStore.edit { prefs ->
            prefs[Keys.HabitCategoryOrder] = cleaned.joinToString(",")
        }
    }

    suspend fun addCustomHabitGroup(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val key = trimmed.lowercase()
        context.dataStore.edit { prefs ->
            prefs[Keys.CustomHabitGroups] = prefs[Keys.CustomHabitGroups].orEmpty() + trimmed
            val order = parseCategoryOrder(prefs[Keys.HabitCategoryOrder]).toMutableList()
            if (key !in order) order += key
            prefs[Keys.HabitCategoryOrder] = order.joinToString(",")
        }
    }

    suspend fun removeCustomHabitGroup(name: String) {
        val key = name.trim().lowercase()
        if (key.isEmpty()) return
        context.dataStore.edit { prefs ->
            val next = prefs[Keys.CustomHabitGroups].orEmpty()
                .filterNot { it.trim().lowercase() == key }
                .toSet()
            prefs[Keys.CustomHabitGroups] = next
            val order = parseCategoryOrder(prefs[Keys.HabitCategoryOrder]).filterNot { it == key }
            prefs[Keys.HabitCategoryOrder] = order.joinToString(",")
        }
    }

    private fun parseCategoryOrder(raw: String?): List<String> {
        val stored = raw
            ?.split(',')
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        return stored.ifEmpty { com.health.lifeplus.domain.TrackingCategoryOrder }
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            onboardingComplete = prefs[Keys.OnboardingComplete] ?: false,
            activeProfileId = prefs[Keys.ActiveProfileId],
            palette = LifePalette.fromStored(prefs[Keys.Palette]),
            themeMode = ThemeMode.fromStored(prefs[Keys.ThemeMode]),
            environment = prefs[Keys.Environment]?.let { AppEnvironment.fromStored(it) }
                ?: if (ThemeMode.fromStored(prefs[Keys.ThemeMode]) == ThemeMode.DARK) {
                    AppEnvironment.DARK
                } else {
                    AppEnvironment.LIGHT
                },
            callAccessEnabled = prefs[Keys.CallAccessEnabled] ?: true,
            messageAccessEnabled = prefs[Keys.MessageAccessEnabled] ?: true,
            notificationsEnabled = prefs[Keys.NotificationsEnabled] ?: true,
            metricUnits = prefs[Keys.MetricUnits] ?: true,
            pinHash = prefs[Keys.PinHash],
            patternHash = prefs[Keys.PatternHash],
            lockCredentialKind = LockCredentialKind.fromStored(prefs[Keys.LockCredentialKind]),
            widgetUnlockDurationMinutes = prefs[Keys.WidgetUnlockDurationMin] ?: 2,
            flagSecure = prefs[Keys.FlagSecure] ?: false,
            widgetUnlockUntilEpochMillis = prefs[Keys.WidgetUnlockUntil] ?: 0L,
            autoLockTimeoutMinutes = prefs[Keys.AutoLockTimeout] ?: 0,
            quietHoursEnabled = prefs[Keys.QuietHoursEnabled] ?: false,
            quietHoursStartMinute = prefs[Keys.QuietHoursStart] ?: 22 * 60,
            quietHoursEndMinute = prefs[Keys.QuietHoursEnd] ?: 7 * 60,
            skipReminderWhenGoalMet = prefs[Keys.SkipReminderGoalMet] ?: false,
            reminderSnoozeMinutes = prefs[Keys.ReminderSnoozeMin] ?: 10,
            stepSyncEnabled = prefs[Keys.StepSyncEnabled] ?: false,
            usageStatsSyncEnabled = prefs[Keys.UsageStatsSyncEnabled] ?: false,
            lastUnlockedEpochMillis = prefs[Keys.LastUnlocked] ?: 0L,
        )
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { it[Keys.OnboardingComplete] = complete }
    }

    suspend fun setActiveProfileId(id: Long) {
        context.dataStore.edit { it[Keys.ActiveProfileId] = id }
    }

    suspend fun setPalette(palette: LifePalette) {
        context.dataStore.edit { it[Keys.Palette] = palette.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.ThemeMode] = mode.name }
    }

    suspend fun setEnvironment(environment: AppEnvironment) {
        context.dataStore.edit {
            it[Keys.Environment] = environment.name
            it[Keys.Palette] = environment.palette.name
            it[Keys.ThemeMode] = environment.themeMode.name
        }
    }

    suspend fun setCallAccessEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CallAccessEnabled] = enabled }
    }

    suspend fun setMessageAccessEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MessageAccessEnabled] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NotificationsEnabled] = enabled }
    }

    suspend fun setMetricUnits(metric: Boolean) {
        context.dataStore.edit { it[Keys.MetricUnits] = metric }
    }

    suspend fun setPinHash(hash: String?) {
        context.dataStore.edit {
            if (hash == null) it.remove(Keys.PinHash) else it[Keys.PinHash] = hash
        }
    }

    suspend fun setPatternHash(hash: String?) {
        context.dataStore.edit {
            if (hash == null) it.remove(Keys.PatternHash) else it[Keys.PatternHash] = hash
        }
    }

    suspend fun setLockCredentialKind(kind: LockCredentialKind) {
        context.dataStore.edit { it[Keys.LockCredentialKind] = kind.name }
    }

    suspend fun setWidgetUnlockDurationMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.WidgetUnlockDurationMin] = minutes.coerceIn(1, 60) }
    }

    suspend fun setFlagSecure(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FlagSecure] = enabled }
    }

    suspend fun setWidgetUnlockUntil(epochMillis: Long) {
        context.dataStore.edit { it[Keys.WidgetUnlockUntil] = epochMillis }
    }

    suspend fun extendWidgetUnlock(durationMillis: Long, nowEpochMillis: Long) {
        context.dataStore.edit {
            val until = maxOf(nowEpochMillis + durationMillis, it[Keys.WidgetUnlockUntil] ?: 0L)
            it[Keys.WidgetUnlockUntil] = until
        }
    }

    suspend fun touchUnlocked(nowEpochMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[Keys.LastUnlocked] = nowEpochMillis }
    }

    suspend fun setAutoLockTimeoutMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.AutoLockTimeout] = minutes.coerceAtLeast(0) }
    }

    suspend fun setQuietHours(enabled: Boolean, startMinute: Int, endMinute: Int) {
        context.dataStore.edit {
            it[Keys.QuietHoursEnabled] = enabled
            it[Keys.QuietHoursStart] = startMinute
            it[Keys.QuietHoursEnd] = endMinute
        }
    }

    suspend fun setSkipReminderWhenGoalMet(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SkipReminderGoalMet] = enabled }
    }

    suspend fun setReminderSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.ReminderSnoozeMin] = minutes.coerceAtLeast(1) }
    }

    suspend fun setStepSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.StepSyncEnabled] = enabled }
    }

    suspend fun setUsageStatsSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.UsageStatsSyncEnabled] = enabled }
    }

    /** Item ids already celebrated for [dayKey] (yyyy-MM-dd). */
    suspend fun celebratedGoalIdsFor(dayKey: String): Set<Long> {
        val entries = context.dataStore.data.first()[Keys.CelebratedGoals].orEmpty()
        return entries.mapNotNull { entry ->
            val parts = entry.split(':', limit = 2)
            if (parts.size == 2 && parts[0] == dayKey) parts[1].toLongOrNull() else null
        }.toSet()
    }

    suspend fun markGoalsCelebrated(dayKey: String, ids: List<Long>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            val next = prefs[Keys.CelebratedGoals].orEmpty().toMutableSet()
            ids.forEach { id -> next += "$dayKey:$id" }
            prefs[Keys.CelebratedGoals] = next
        }
    }
}