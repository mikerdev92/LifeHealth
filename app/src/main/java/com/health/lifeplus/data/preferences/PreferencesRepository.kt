package com.health.lifeplus.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.health.lifeplus.domain.TrackingCategoryOrder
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
        // Device-wide
        val OnboardingComplete = booleanPreferencesKey("onboarding_complete")
        val ActiveProfileId = longPreferencesKey("active_profile_id")
        val PinHash = stringPreferencesKey("pin_hash")
        val PatternHash = stringPreferencesKey("pattern_hash")
        val LockCredentialKind = stringPreferencesKey("lock_credential_kind")
        val FlagSecure = booleanPreferencesKey("flag_secure")
        val WidgetUnlockUntil = longPreferencesKey("widget_unlock_until")
        val LastUnlocked = longPreferencesKey("last_unlocked_epoch")
        val LegacySeeded = booleanPreferencesKey("profile_settings_legacy_seeded")
        val EffectsLevel = stringPreferencesKey("effects_level")

        // Legacy global keys (read only for one-time seed into the first profile)
        val Palette = stringPreferencesKey("palette")
        val ThemeMode = stringPreferencesKey("theme_mode")
        val MetricUnits = booleanPreferencesKey("metric_units")
        val WidgetUnlockDurationMin = intPreferencesKey("widget_unlock_duration_min")
        val AutoLockTimeout = intPreferencesKey("auto_lock_timeout_min")
        val QuietHoursEnabled = booleanPreferencesKey("quiet_hours_enabled")
        val QuietHoursStart = intPreferencesKey("quiet_hours_start_min")
        val QuietHoursEnd = intPreferencesKey("quiet_hours_end_min")
        val SkipReminderGoalMet = booleanPreferencesKey("skip_reminder_goal_met")
        val ReminderSnoozeMin = intPreferencesKey("reminder_snooze_min")
        val StepSyncEnabled = booleanPreferencesKey("step_sync_enabled")
        val UsageStatsSyncEnabled = booleanPreferencesKey("usage_stats_sync_enabled")
        val CelebratedGoals = stringSetPreferencesKey("celebrated_goals")
        val CustomHabitGroups = stringSetPreferencesKey("custom_habit_groups")
        val HabitCategoryOrder = stringPreferencesKey("habit_category_order")
        val Environment = stringPreferencesKey("app_environment")
        val CallAccessEnabled = booleanPreferencesKey("call_access_enabled")
        val MessageAccessEnabled = booleanPreferencesKey("message_access_enabled")
        val NotificationsEnabled = booleanPreferencesKey("notifications_enabled")
    }

    private fun profileSettingsKey(profileId: Long) =
        stringPreferencesKey("profile_settings_$profileId")

    private fun readProfileSettings(prefs: Preferences, profileId: Long): ProfileSettings {
        val raw = prefs[profileSettingsKey(profileId)]
        return if (!raw.isNullOrBlank()) {
            ProfileSettings.fromJson(raw)
        } else {
            ProfileSettings()
        }
    }

    private fun legacyAsProfileSettings(prefs: Preferences): ProfileSettings {
        val themeMode = ThemeMode.fromStored(prefs[Keys.ThemeMode])
        val environment = prefs[Keys.Environment]?.let { AppEnvironment.fromStored(it) }
            ?: if (themeMode == ThemeMode.DARK) AppEnvironment.DARK else AppEnvironment.LIGHT
        return ProfileSettings(
            environment = environment,
            palette = if (prefs[Keys.Palette] != null) {
                LifePalette.fromStored(prefs[Keys.Palette])
            } else {
                environment.palette
            },
            themeMode = if (prefs[Keys.ThemeMode] != null) themeMode else environment.themeMode,
            callAccessEnabled = prefs[Keys.CallAccessEnabled] ?: true,
            messageAccessEnabled = prefs[Keys.MessageAccessEnabled] ?: true,
            notificationsEnabled = prefs[Keys.NotificationsEnabled] ?: true,
            metricUnits = prefs[Keys.MetricUnits] ?: true,
            widgetUnlockDurationMinutes = prefs[Keys.WidgetUnlockDurationMin] ?: 2,
            autoLockTimeoutMinutes = prefs[Keys.AutoLockTimeout] ?: 0,
            quietHoursEnabled = prefs[Keys.QuietHoursEnabled] ?: false,
            quietHoursStartMinute = prefs[Keys.QuietHoursStart] ?: 22 * 60,
            quietHoursEndMinute = prefs[Keys.QuietHoursEnd] ?: 7 * 60,
            skipReminderWhenGoalMet = prefs[Keys.SkipReminderGoalMet] ?: false,
            reminderSnoozeMinutes = prefs[Keys.ReminderSnoozeMin] ?: 10,
            stepSyncEnabled = prefs[Keys.StepSyncEnabled] ?: false,
            usageStatsSyncEnabled = prefs[Keys.UsageStatsSyncEnabled] ?: false,
            customHabitGroups = prefs[Keys.CustomHabitGroups].orEmpty(),
            habitCategoryOrder = prefs[Keys.HabitCategoryOrder],
            celebratedGoals = prefs[Keys.CelebratedGoals].orEmpty(),
        )
    }

    private fun parseCategoryOrder(raw: String?): List<String> {
        val stored = raw
            ?.split(',')
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        return stored.ifEmpty { TrackingCategoryOrder }
    }

    private fun mergeUserPreferences(prefs: Preferences, profileOverride: Long? = null): UserPreferences {
        val activeId = profileOverride ?: prefs[Keys.ActiveProfileId]
        val profile = if (activeId != null && activeId > 0L) {
            readProfileSettings(prefs, activeId)
        } else {
            ProfileSettings()
        }
        return UserPreferences(
            onboardingComplete = prefs[Keys.OnboardingComplete] ?: false,
            activeProfileId = activeId,
            palette = profile.palette,
            themeMode = profile.themeMode,
            environment = profile.environment,
            ambientEffect = profile.ambientEffect,
            callAccessEnabled = profile.callAccessEnabled,
            messageAccessEnabled = profile.messageAccessEnabled,
            notificationsEnabled = profile.notificationsEnabled,
            metricUnits = profile.metricUnits,
            pinHash = prefs[Keys.PinHash],
            patternHash = prefs[Keys.PatternHash],
            lockCredentialKind = LockCredentialKind.fromStored(prefs[Keys.LockCredentialKind]),
            widgetUnlockDurationMinutes = profile.widgetUnlockDurationMinutes,
            flagSecure = prefs[Keys.FlagSecure] ?: false,
            widgetUnlockUntilEpochMillis = prefs[Keys.WidgetUnlockUntil] ?: 0L,
            autoLockTimeoutMinutes = profile.autoLockTimeoutMinutes,
            quietHoursEnabled = profile.quietHoursEnabled,
            quietHoursStartMinute = profile.quietHoursStartMinute,
            quietHoursEndMinute = profile.quietHoursEndMinute,
            skipReminderWhenGoalMet = profile.skipReminderWhenGoalMet,
            reminderSnoozeMinutes = profile.reminderSnoozeMinutes,
            stepSyncEnabled = profile.stepSyncEnabled,
            usageStatsSyncEnabled = profile.usageStatsSyncEnabled,
            lastUnlockedEpochMillis = prefs[Keys.LastUnlocked] ?: 0L,
            effectsLevel = com.health.lifeplus.domain.EffectsLevel.fromStored(prefs[Keys.EffectsLevel]),
        )
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { mergeUserPreferences(it) }

    /**
     * Settings as they apply to [profileId] (quiet hours, skip-when-met, ...), whichever
     * profile is open. Reminders belong to a profile and must follow its own settings.
     */
    suspend fun preferencesForProfile(profileId: Long): UserPreferences =
        mergeUserPreferences(context.dataStore.data.first(), profileOverride = profileId)

    fun observeCustomHabitGroups(profileId: Long): Flow<Set<String>> =
        context.dataStore.data.map { readProfileSettings(it, profileId).customHabitGroups }

    fun observeHabitCategoryOrder(profileId: Long): Flow<List<String>> =
        context.dataStore.data.map { prefs ->
            parseCategoryOrder(readProfileSettings(prefs, profileId).habitCategoryOrder)
        }

    fun observeCustomHabitGroups(): Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            val id = prefs[Keys.ActiveProfileId] ?: return@map emptySet()
            readProfileSettings(prefs, id).customHabitGroups
        }

    fun observeHabitCategoryOrder(): Flow<List<String>> =
        context.dataStore.data.map { prefs ->
            val id = prefs[Keys.ActiveProfileId] ?: return@map TrackingCategoryOrder
            parseCategoryOrder(readProfileSettings(prefs, id).habitCategoryOrder)
        }

    private fun seedIfMissing(prefs: MutablePreferences, profileId: Long, defaults: ProfileSettings) {
        val key = profileSettingsKey(profileId)
        if (prefs[key].isNullOrBlank()) {
            prefs[key] = defaults.toJson().toString()
        }
    }

    private suspend fun editActiveProfile(transform: (ProfileSettings) -> ProfileSettings) {
        context.dataStore.edit { prefs ->
            val id = prefs[Keys.ActiveProfileId] ?: return@edit
            if (id <= 0L) return@edit
            seedIfMissing(prefs, id, ProfileSettings())
            val current = readProfileSettings(prefs, id)
            prefs[profileSettingsKey(id)] = transform(current).toJson().toString()
        }
    }

    /** Independent defaults for a new profile — does not copy the active profile. */
    suspend fun ensureDefaultSettingsForProfile(profileId: Long) {
        if (profileId <= 0L) return
        context.dataStore.edit { prefs ->
            seedIfMissing(prefs, profileId, ProfileSettings())
        }
    }

    /**
     * One-time: copy old global prefs into the current active profile so existing users
     * keep their appearance/settings after the per-profile split.
     */
    suspend fun migrateLegacyGlobalSettingsIfNeeded() {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.LegacySeeded] == true) return@edit
            val id = prefs[Keys.ActiveProfileId] ?: return@edit
            if (id <= 0L) return@edit
            val key = profileSettingsKey(id)
            if (prefs[key].isNullOrBlank()) {
                prefs[key] = legacyAsProfileSettings(prefs).toJson().toString()
            }
            prefs[Keys.LegacySeeded] = true
        }
    }

    suspend fun setHabitCategoryOrder(order: List<String>) {
        val cleaned = order.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        editActiveProfile { it.copy(habitCategoryOrder = cleaned.joinToString(",")) }
    }

    suspend fun addCustomHabitGroup(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val key = trimmed.lowercase()
        editActiveProfile { current ->
            val groups = current.customHabitGroups + trimmed
            val order = parseCategoryOrder(current.habitCategoryOrder).toMutableList()
            if (key !in order) order += key
            current.copy(
                customHabitGroups = groups,
                habitCategoryOrder = order.joinToString(","),
            )
        }
    }

    suspend fun removeCustomHabitGroup(name: String) {
        val key = name.trim().lowercase()
        if (key.isEmpty()) return
        editActiveProfile { current ->
            current.copy(
                customHabitGroups = current.customHabitGroups
                    .filterNot { it.trim().lowercase() == key }
                    .toSet(),
                habitCategoryOrder = parseCategoryOrder(current.habitCategoryOrder)
                    .filterNot { it == key }
                    .joinToString(","),
            )
        }
    }

    /** Device-wide: the hardware is the same whichever profile is open. */
    suspend fun setEffectsLevel(level: com.health.lifeplus.domain.EffectsLevel) {
        context.dataStore.edit { it[Keys.EffectsLevel] = level.name }
        // Home widgets follow the same level: repaint them now.
        runCatching { com.health.lifeplus.widget.refreshLifePlusWidgetsNow(context) }
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { it[Keys.OnboardingComplete] = complete }
    }

    suspend fun setActiveProfileId(id: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ActiveProfileId] = id
            seedIfMissing(prefs, id, ProfileSettings())
        }
    }

    suspend fun setPalette(palette: LifePalette) {
        editActiveProfile { it.copy(palette = palette) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        editActiveProfile { it.copy(themeMode = mode) }
    }

    suspend fun setEnvironment(environment: AppEnvironment) {
        editActiveProfile {
            it.copy(
                environment = environment,
                palette = environment.palette,
                themeMode = environment.themeMode,
            )
        }
    }

    suspend fun setAmbientEffect(effect: AmbientEffect) {
        editActiveProfile { it.copy(ambientEffect = effect) }
        runCatching { com.health.lifeplus.widget.refreshLifePlusWidgetsNow(context) }
    }

    suspend fun setCallAccessEnabled(enabled: Boolean) {
        editActiveProfile { it.copy(callAccessEnabled = enabled) }
    }

    suspend fun setMessageAccessEnabled(enabled: Boolean) {
        editActiveProfile { it.copy(messageAccessEnabled = enabled) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        editActiveProfile { it.copy(notificationsEnabled = enabled) }
    }

    suspend fun setMetricUnits(metric: Boolean) {
        editActiveProfile { it.copy(metricUnits = metric) }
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
        editActiveProfile { it.copy(widgetUnlockDurationMinutes = minutes.coerceIn(1, 60)) }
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
        editActiveProfile { it.copy(autoLockTimeoutMinutes = minutes.coerceAtLeast(0)) }
    }

    suspend fun setQuietHours(enabled: Boolean, startMinute: Int, endMinute: Int) {
        editActiveProfile {
            it.copy(
                quietHoursEnabled = enabled,
                quietHoursStartMinute = startMinute,
                quietHoursEndMinute = endMinute,
            )
        }
    }

    suspend fun setSkipReminderWhenGoalMet(enabled: Boolean) {
        editActiveProfile { it.copy(skipReminderWhenGoalMet = enabled) }
    }

    suspend fun setReminderSnoozeMinutes(minutes: Int) {
        editActiveProfile { it.copy(reminderSnoozeMinutes = minutes.coerceAtLeast(1)) }
    }

    suspend fun setStepSyncEnabled(enabled: Boolean) {
        editActiveProfile { it.copy(stepSyncEnabled = enabled) }
    }

    suspend fun setUsageStatsSyncEnabled(enabled: Boolean) {
        editActiveProfile { it.copy(usageStatsSyncEnabled = enabled) }
    }

    suspend fun celebratedGoalIdsFor(dayKey: String): Set<Long> {
        val prefs = context.dataStore.data.first()
        val id = prefs[Keys.ActiveProfileId] ?: return emptySet()
        val entries = readProfileSettings(prefs, id).celebratedGoals
        return entries.mapNotNull { entry ->
            val parts = entry.split(':', limit = 2)
            if (parts.size == 2 && parts[0] == dayKey) parts[1].toLongOrNull() else null
        }.toSet()
    }

    suspend fun markGoalsCelebrated(dayKey: String, ids: List<Long>) {
        if (ids.isEmpty()) return
        editActiveProfile { current ->
            val next = current.celebratedGoals.toMutableSet()
            ids.forEach { itemId -> next += "$dayKey:$itemId" }
            current.copy(celebratedGoals = next)
        }
    }

    suspend fun clearSettingsForProfile(profileId: Long) {
        if (profileId <= 0L) return
        context.dataStore.edit { it.remove(profileSettingsKey(profileId)) }
    }
}
