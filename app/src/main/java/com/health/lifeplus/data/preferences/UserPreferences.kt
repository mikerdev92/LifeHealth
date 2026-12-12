package com.health.lifeplus.data.preferences

enum class LifePalette {
    SUNSET,
    TWILIGHT,
    FOREST,
    OCEAN,
    AURORA,
    ;

    companion object {
        fun fromStored(value: String?): LifePalette =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SUNSET
    }
}

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
    ;

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class AppEnvironment {
    GIRL,
    BOY,
    LIGHT,
    DARK,
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER,
    ;

    val usesDarkTheme: Boolean get() = this == DARK

    val palette: LifePalette
        get() = when (this) {
            GIRL -> LifePalette.TWILIGHT
            BOY -> LifePalette.OCEAN
            LIGHT -> LifePalette.SUNSET
            DARK -> LifePalette.TWILIGHT
            SPRING -> LifePalette.FOREST
            SUMMER -> LifePalette.SUNSET
            AUTUMN -> LifePalette.SUNSET
            WINTER -> LifePalette.OCEAN
        }

    val themeMode: ThemeMode get() = if (usesDarkTheme) ThemeMode.DARK else ThemeMode.LIGHT

    companion object {
        fun fromStored(value: String?): AppEnvironment =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LIGHT
    }
}

/** Living background effect drawn over the scenic background (per profile). */
enum class AmbientEffect {
    AUTO,
    SNOW,
    RAIN,
    SHINE,
    WIND,
    PETALS,
    OFF,
    ;

    /** AUTO follows the chosen environment so the scene feels natural. */
    fun resolve(environment: AppEnvironment): AmbientEffect = if (this != AUTO) this else when (environment) {
        AppEnvironment.WINTER -> SNOW
        AppEnvironment.SPRING, AppEnvironment.GIRL -> PETALS
        AppEnvironment.AUTUMN -> WIND
        AppEnvironment.DARK -> SHINE
        AppEnvironment.SUMMER, AppEnvironment.LIGHT, AppEnvironment.BOY -> SHINE
    }

    companion object {
        fun fromStored(value: String?): AmbientEffect =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: AUTO
    }
}

data class UserPreferences(
    val onboardingComplete: Boolean = false,
    val activeProfileId: Long? = null,
    val palette: LifePalette = LifePalette.SUNSET,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val environment: AppEnvironment = AppEnvironment.LIGHT,
    val ambientEffect: AmbientEffect = AmbientEffect.AUTO,
    val callAccessEnabled: Boolean = true,
    val messageAccessEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val metricUnits: Boolean = true,
    val pinHash: String? = null,
    val patternHash: String? = null,
    val lockCredentialKind: LockCredentialKind = LockCredentialKind.PIN,
    val widgetUnlockDurationMinutes: Int = 2,
    val flagSecure: Boolean = false,
    val widgetUnlockUntilEpochMillis: Long = 0L,
    val autoLockTimeoutMinutes: Int = 0,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinute: Int = 22 * 60,
    val quietHoursEndMinute: Int = 7 * 60,
    val skipReminderWhenGoalMet: Boolean = false,
    val reminderSnoozeMinutes: Int = 10,
    val stepSyncEnabled: Boolean = false,
    val usageStatsSyncEnabled: Boolean = false,
    val lastUnlockedEpochMillis: Long = 0L,
    /** Glass / animation level for this device; null until chosen (the recommendation applies). */
    val effectsLevel: com.health.lifeplus.domain.EffectsLevel? = null,
) {
    fun hasAppLock(): Boolean = pinHash != null || patternHash != null

    fun widgetUnlocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
        !hasAppLock() || widgetUnlockUntilEpochMillis > nowMillis

    fun shouldAutoLock(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!hasAppLock() || autoLockTimeoutMinutes <= 0) return false
        val timeout = autoLockTimeoutMinutes * 60_000L
        return nowMillis - lastUnlockedEpochMillis > timeout
    }
}