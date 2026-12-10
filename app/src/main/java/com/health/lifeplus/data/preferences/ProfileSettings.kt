package com.health.lifeplus.data.preferences

import org.json.JSONArray
import org.json.JSONObject

/** Settings that belong to one profile (appearance, access, reminders prefs, habit groups). */
data class ProfileSettings(
    val environment: AppEnvironment = AppEnvironment.LIGHT,
    val palette: LifePalette = LifePalette.SUNSET,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val ambientEffect: AmbientEffect = AmbientEffect.AUTO,
    val callAccessEnabled: Boolean = true,
    val messageAccessEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val metricUnits: Boolean = true,
    val widgetUnlockDurationMinutes: Int = 2,
    val autoLockTimeoutMinutes: Int = 0,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinute: Int = 22 * 60,
    val quietHoursEndMinute: Int = 7 * 60,
    val skipReminderWhenGoalMet: Boolean = false,
    val reminderSnoozeMinutes: Int = 10,
    val stepSyncEnabled: Boolean = false,
    val usageStatsSyncEnabled: Boolean = false,
    val customHabitGroups: Set<String> = emptySet(),
    val habitCategoryOrder: String? = null,
    val celebratedGoals: Set<String> = emptySet(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("environment", environment.name)
        put("palette", palette.name)
        put("themeMode", themeMode.name)
        put("ambientEffect", ambientEffect.name)
        put("callAccessEnabled", callAccessEnabled)
        put("messageAccessEnabled", messageAccessEnabled)
        put("notificationsEnabled", notificationsEnabled)
        put("metricUnits", metricUnits)
        put("widgetUnlockDurationMinutes", widgetUnlockDurationMinutes)
        put("autoLockTimeoutMinutes", autoLockTimeoutMinutes)
        put("quietHoursEnabled", quietHoursEnabled)
        put("quietHoursStartMinute", quietHoursStartMinute)
        put("quietHoursEndMinute", quietHoursEndMinute)
        put("skipReminderWhenGoalMet", skipReminderWhenGoalMet)
        put("reminderSnoozeMinutes", reminderSnoozeMinutes)
        put("stepSyncEnabled", stepSyncEnabled)
        put("usageStatsSyncEnabled", usageStatsSyncEnabled)
        put("customHabitGroups", JSONArray(customHabitGroups.toList()))
        put("habitCategoryOrder", habitCategoryOrder)
        put("celebratedGoals", JSONArray(celebratedGoals.toList()))
    }

    companion object {
        fun fromJson(raw: String?): ProfileSettings {
            if (raw.isNullOrBlank()) return ProfileSettings()
            return runCatching {
                val json = JSONObject(raw)
                ProfileSettings(
                    environment = AppEnvironment.fromStored(json.optString("environment").ifEmpty { null }),
                    palette = LifePalette.fromStored(json.optString("palette").ifEmpty { null }),
                    themeMode = ThemeMode.fromStored(json.optString("themeMode").ifEmpty { null }),
                    ambientEffect = AmbientEffect.fromStored(json.optString("ambientEffect").ifEmpty { null }),
                    callAccessEnabled = json.optBoolean("callAccessEnabled", true),
                    messageAccessEnabled = json.optBoolean("messageAccessEnabled", true),
                    notificationsEnabled = json.optBoolean("notificationsEnabled", true),
                    metricUnits = json.optBoolean("metricUnits", true),
                    widgetUnlockDurationMinutes = json.optInt("widgetUnlockDurationMinutes", 2),
                    autoLockTimeoutMinutes = json.optInt("autoLockTimeoutMinutes", 0),
                    quietHoursEnabled = json.optBoolean("quietHoursEnabled", false),
                    quietHoursStartMinute = json.optInt("quietHoursStartMinute", 22 * 60),
                    quietHoursEndMinute = json.optInt("quietHoursEndMinute", 7 * 60),
                    skipReminderWhenGoalMet = json.optBoolean("skipReminderWhenGoalMet", false),
                    reminderSnoozeMinutes = json.optInt("reminderSnoozeMinutes", 10),
                    stepSyncEnabled = json.optBoolean("stepSyncEnabled", false),
                    usageStatsSyncEnabled = json.optBoolean("usageStatsSyncEnabled", false),
                    customHabitGroups = json.optJSONArray("customHabitGroups").toStringSet(),
                    habitCategoryOrder = json.optString("habitCategoryOrder").takeIf { it.isNotBlank() && it != "null" },
                    celebratedGoals = json.optJSONArray("celebratedGoals").toStringSet(),
                )
            }.getOrDefault(ProfileSettings())
        }

        private fun JSONArray?.toStringSet(): Set<String> {
            if (this == null) return emptySet()
            return buildSet {
                for (i in 0 until length()) {
                    val value = optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }
    }
}
