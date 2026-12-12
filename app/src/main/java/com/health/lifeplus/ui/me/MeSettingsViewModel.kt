package com.health.lifeplus.ui.me

import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import com.health.lifeplus.data.ItemsRepository
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.data.preferences.LockCredentialKind
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.data.preferences.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.BackupRepository
import com.health.lifeplus.data.DataWipeRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.RemindersRepository
import com.health.lifeplus.data.StepSyncRepository
import com.health.lifeplus.data.UsageStatsSyncRepository
import com.health.lifeplus.widget.refreshLifePlusWidgets
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.reminder.ReminderScheduler
import com.health.lifeplus.security.PinManager
import com.health.lifeplus.security.signPattern
import com.health.lifeplus.security.verifyPattern
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import com.health.lifeplus.work.WorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class MeSettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferences: PreferencesRepository,
    private val profilesRepository: ProfilesRepository,
    private val remindersRepository: RemindersRepository,
    private val scheduler: ReminderScheduler,
    private val backupRepository: BackupRepository,
    private val pinManager: PinManager,
    private val stepSyncRepository: StepSyncRepository,
    private val usageStatsSyncRepository: UsageStatsSyncRepository,
    private val dataWipeRepository: DataWipeRepository,
    private val itemsRepository: ItemsRepository,
    private val database: com.health.lifeplus.data.local.LifePlusDatabase,
) : ViewModel() {
    val prefs: StateFlow<UserPreferences> =
        preferences.preferences.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())
    val profiles = profilesRepository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeProfileId = profilesRepository.activeProfileId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    fun reminders(profileId: Long) = remindersRepository.observe(profileId)

    fun setPalette(palette: LifePalette) = viewModelScope.launch { preferences.setPalette(palette) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.setThemeMode(mode) }
    fun setEnvironment(environment: com.health.lifeplus.data.preferences.AppEnvironment) =
        viewModelScope.launch { preferences.setEnvironment(environment) }
    fun setAmbientEffect(effect: com.health.lifeplus.data.preferences.AmbientEffect) =
        viewModelScope.launch { preferences.setAmbientEffect(effect) }
    fun setCallAccessEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setCallAccessEnabled(enabled) }
    fun setMessageAccessEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setMessageAccessEnabled(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setNotificationsEnabled(enabled) }
    fun setFlagSecure(on: Boolean) = viewModelScope.launch { preferences.setFlagSecure(on) }
    fun switchProfile(id: Long, onDone: (() -> Unit)? = null) = viewModelScope.launch {
        profilesRepository.switchProfile(id)
        onDone?.invoke()
    }
    fun createProfile(name: String) = viewModelScope.launch { profilesRepository.createProfile(name) }

    fun createDetailedProfile(
        name: String,
        gender: String?,
        birthDate: String?,
        heightCm: Double?,
        weightKg: Double?,
        bloodGroup: String?,
        onDone: () -> Unit,
    ) = viewModelScope.launch {
        profilesRepository.createProfile(
            name = name,
            gender = gender,
            birthDate = birthDate,
            heightCm = heightCm,
            weightKg = weightKg,
            bloodGroup = bloodGroup,
        )
        onDone()
    }

    fun deleteProfile(id: Long, onDone: () -> Unit) = viewModelScope.launch {
        if (profiles.value.size <= 1) return@launch
        profilesRepository.deleteProfile(id)
        onDone()
    }

    fun prunePlaceholders() = viewModelScope.launch {
        profilesRepository.prunePlaceholderProfiles()
    }

    fun updateProfile(id: Long, transform: (ProfileEntity) -> ProfileEntity) = viewModelScope.launch {
        val current = profiles.value.firstOrNull { it.id == id } ?: return@launch
        profilesRepository.updateProfile(transform(current))
    }

    fun setProfileAvatarFromUri(profileId: Long, uri: android.net.Uri) = viewModelScope.launch {
        val key = withContext(Dispatchers.IO) {
            com.health.lifeplus.domain.ProfileAvatars.importFromUri(appContext, uri)
        } ?: return@launch
        updateProfile(profileId) { it.copy(avatarKey = key) }
    }

    fun setProfileAvatarFromPath(profileId: Long, path: String) = viewModelScope.launch {
        val key = withContext(Dispatchers.IO) {
            com.health.lifeplus.domain.ProfileAvatars.importFromFile(appContext, java.io.File(path))
        } ?: return@launch
        updateProfile(profileId) { it.copy(avatarKey = key) }
    }

    fun clearProfileAvatar(profileId: Long) = viewModelScope.launch {
        updateProfile(profileId) { it.copy(avatarKey = null) }
    }

    fun enabledItems(profileId: Long) = itemsRepository.observeEnabled(profileId)

    /** Items whose goal is already met today (reminders linked to them stay quiet when
     *  "Skip when goal met" is on). Same rule the reminder receiver uses. */
    fun goalMetItemIds(profileId: Long): kotlinx.coroutines.flow.Flow<Set<Long>> =
        kotlinx.coroutines.flow.combine(
            itemsRepository.observeEnabled(profileId),
            database.records().observeDay(profileId, java.time.LocalDate.now().toString()),
            preferences.preferences,
        ) { items, records, prefs ->
            val byItem = records.groupBy { it.itemId }
            val forced = prefs.copy(skipReminderWhenGoalMet = true)
            items.filter { item ->
                com.health.lifeplus.reminder.ReminderDelivery.goalMetSkip(
                    forced,
                    item,
                    byItem[item.id].orEmpty().map { it.value },
                )
            }.map { it.id }.toSet()
        }

    fun addReminder(
        profileId: Long,
        label: String,
        itemId: Long?,
        hour: Int,
        minute: Int,
        weekdayMask: Int,
    ) = viewModelScope.launch {
        val id = remindersRepository.insert(
            ReminderEntity(
                profileId = profileId,
                itemId = itemId,
                label = label,
                hour = hour.coerceIn(0, 23),
                minute = minute.coerceIn(0, 59),
                weekdayMask = weekdayMask,
                enabled = true,
            ),
        )
        remindersRepository.get(id)?.let(scheduler::schedule)
    }

    fun updateReminder(reminder: ReminderEntity) = viewModelScope.launch {
        remindersRepository.update(reminder)
        scheduler.schedule(reminder)
    }

    fun updateReminderWeekdays(reminder: ReminderEntity, mask: Int) = viewModelScope.launch {
        val updated = reminder.copy(weekdayMask = mask)
        remindersRepository.update(updated)
        scheduler.schedule(updated)
    }

    /** Whether Android lets reminders fire on the exact minute ("Alarms & reminders"). */
    fun exactAlarmsAllowed(): Boolean = scheduler.exactAllowed()

    /** Re-arm all reminders (e.g. after exact timing was just allowed). */
    fun rescheduleReminders() = viewModelScope.launch {
        scheduler.rescheduleAll(remindersRepository.all())
    }

    fun deleteReminder(profileId: Long, id: Long) = viewModelScope.launch {
        scheduler.cancel(id)
        remindersRepository.delete(profileId, id)
    }

    fun setPin(pin: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.setPinHash(pinManager.signPin(pin))
            preferences.setPatternHash(null)
            preferences.setLockCredentialKind(LockCredentialKind.PIN)
            preferences.setWidgetUnlockUntil(0L)
            WorkScheduler.cancelWidgetRelock(appContext)
            refreshLifePlusWidgets(appContext)
            onDone()
        }
    }

    fun setPattern(dots: List<Int>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.setPatternHash(pinManager.signPattern(dots))
            preferences.setPinHash(null)
            preferences.setLockCredentialKind(LockCredentialKind.PATTERN)
            preferences.setWidgetUnlockUntil(0L)
            WorkScheduler.cancelWidgetRelock(appContext)
            refreshLifePlusWidgets(appContext)
            onDone()
        }
    }

    fun clearLock(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.setPinHash(null)
            preferences.setPatternHash(null)
            preferences.setWidgetUnlockUntil(0L)
            WorkScheduler.cancelWidgetRelock(appContext)
            refreshLifePlusWidgets(appContext)
            onDone()
        }
    }

    fun setLockCredentialKind(kind: LockCredentialKind) =
        viewModelScope.launch { preferences.setLockCredentialKind(kind) }

    fun setWidgetUnlockDurationMinutes(minutes: Int) = viewModelScope.launch {
        val chosen = minutes.coerceIn(1, 60)
        val now = System.currentTimeMillis()
        val open = preferences.preferences.first().widgetUnlockUntilEpochMillis > now
        preferences.setWidgetUnlockDurationMinutes(chosen)
        if (open) {
            preferences.setWidgetUnlockUntil(now + chosen * 60_000L)
            WorkScheduler.scheduleWidgetRelock(appContext, chosen * 60_000L)
        }
        refreshLifePlusWidgets(appContext)
    }

    fun verifyPin(pin: String, hash: String) = pinManager.verifyPin(pin, hash)

    fun verifyPattern(dots: List<Int>, hash: String) = pinManager.verifyPattern(dots, hash)

    fun usageAccessSettingsIntent() = usageStatsSyncRepository.usageAccessSettingsIntent()

    suspend fun exportJson(uri: Uri, context: android.content.Context, profileIds: Set<Long>) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open the file")
        output.use { backupRepository.exportJsonV1(it, profileIds) }
    }

    suspend fun importJson(uri: Uri, context: android.content.Context) {
        val stream = context.contentResolver.openInputStream(uri) ?: error("Could not open the file")
        stream.use { input ->
            restoreFrom(context) { backupRepository.importJsonV1(input) }
        }
    }

    suspend fun exportCsv(uri: Uri, context: android.content.Context, profileIds: Set<Long>) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open the file")
        output.use { backupRepository.exportCsv(profileIds, it) }
    }

    suspend fun exportEncrypted(uri: Uri, context: android.content.Context, passphrase: CharArray, profileIds: Set<Long>) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open the file")
        output.use { backupRepository.exportEncryptedJsonV1(it, passphrase, profileIds) }
    }

    suspend fun importEncrypted(uri: Uri, context: android.content.Context, passphrase: CharArray) {
        val stream = context.contentResolver.openInputStream(uri) ?: error("Could not open the file")
        stream.use { input ->
            restoreFrom(context) { backupRepository.importEncryptedJsonV1(input, passphrase) }
        }
    }

    private suspend fun restoreFrom(context: android.content.Context, import: suspend () -> Unit) {
        val previous = remindersRepository.allEnabled()
        try {
            import()
            previous.forEach { scheduler.cancel(it.id) }
            scheduler.rescheduleAll(remindersRepository.allEnabled())
            refreshLifePlusWidgets(context)
        } catch (error: Exception) {
            scheduler.rescheduleAll(previous)
            throw error
        }
    }

    fun setAutoLockTimeout(minutes: Int) = viewModelScope.launch { preferences.setAutoLockTimeoutMinutes(minutes) }
    fun setQuietHours(enabled: Boolean, start: Int, end: Int) =
        viewModelScope.launch { preferences.setQuietHours(enabled, start, end) }
    fun setSkipReminderWhenGoalMet(enabled: Boolean) =
        viewModelScope.launch { preferences.setSkipReminderWhenGoalMet(enabled) }
    fun setStepSyncEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setStepSyncEnabled(enabled) }
    fun deleteActiveProfileData(onDone: () -> Unit = {}) = viewModelScope.launch {
        val profileId = profilesRepository.ensureActiveProfile()
        remindersRepository.allForProfile(profileId).forEach { scheduler.cancel(it.id) }
        dataWipeRepository.clearActiveProfileData()
        refreshLifePlusWidgets(context = appContext)
        onDone()
    }

    fun deleteAllProfilesData(onDone: () -> Unit = {}) = viewModelScope.launch {
        remindersRepository.all().forEach { scheduler.cancel(it.id) }
        dataWipeRepository.clearAllProfilesData()
        refreshLifePlusWidgets(context = appContext)
        onDone()
    }
}
