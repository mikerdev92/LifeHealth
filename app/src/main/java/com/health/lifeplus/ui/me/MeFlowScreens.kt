package com.health.lifeplus.ui.me

import com.health.lifeplus.ui.components.OnScreen
import com.health.lifeplus.ui.components.LiquidToggle
import com.health.lifeplus.ui.components.liquidGlass
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import com.health.lifeplus.ui.components.popupCard
import com.health.lifeplus.ui.components.popupScrim
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.BackupFormatException
import com.health.lifeplus.data.BackupPassphraseException
import com.health.lifeplus.data.ItemsRepository
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.data.preferences.LockCredentialKind
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.data.preferences.ThemeMode
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.dashboard.CompactChip
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.SettingsPageHeader
import com.health.lifeplus.ui.components.GlossyButtonSurface
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.glossyButtonInk
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
import com.health.lifeplus.ui.theme.itemColor
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.lifeplus.data.BackupRepository
import com.health.lifeplus.data.DataWipeRepository
import com.health.lifeplus.data.ProfilesRepository
import com.health.lifeplus.data.RemindersRepository
import com.health.lifeplus.data.StepSyncRepository
import com.health.lifeplus.data.UsageStatsSyncRepository
import com.health.lifeplus.ui.widget.WidgetDesignerScreen
import com.health.lifeplus.widget.refreshLifePlusWidgets
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.reminder.ReminderScheduler
import com.health.lifeplus.security.PinManager
import com.health.lifeplus.security.signPattern
import com.health.lifeplus.security.verifyPattern
import com.health.lifeplus.ui.lock.PatternErrorColor
import com.health.lifeplus.ui.lock.PatternLockPad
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

    fun updateActiveProfile(transform: (ProfileEntity) -> ProfileEntity) = viewModelScope.launch {
        val id = activeProfileId.value
        updateProfile(id, transform)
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

    fun clearPin() {
        viewModelScope.launch { preferences.setPinHash(null) }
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

    fun clearPattern() {
        viewModelScope.launch { preferences.setPatternHash(null) }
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
    fun setUsageSyncEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setUsageStatsSyncEnabled(enabled) }
    fun syncStepsNow() = viewModelScope.launch { stepSyncRepository.syncTodayIfPossible() }
    fun syncUsageNow() = viewModelScope.launch { usageStatsSyncRepository.syncTodayIfPossible() }
    fun stepSyncAvailable() = stepSyncRepository.isAvailable()
    fun usageAccessGranted() = usageStatsSyncRepository.hasUsageAccess()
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


@Composable
fun SecurityScreen(onBack: () -> Unit, viewModel: MeSettingsViewModel = hiltViewModel()) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf("home") }
    var setupOrigin by rememberSaveable { mutableStateOf("first") }
    var confirmActive by rememberSaveable { mutableStateOf(false) }
    var confirmAll by rememberSaveable { mutableStateOf(false) }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val usesPattern = prefs.patternHash != null &&
        (prefs.lockCredentialKind == LockCredentialKind.PATTERN || prefs.pinHash == null)
    val hasLock = prefs.hasAppLock()

    fun finishSetup() {
        unlocked = true
        page = "home"
    }

    when (page) {
        "choose" -> SecurityChoosePage(
            onBack = { page = "home" },
            onPin = {
                setupOrigin = "first"
                page = "pin"
            },
            onPattern = {
                setupOrigin = "first"
                page = "pattern"
            },
        )
        "pin" -> SecurityPinPage(
            onBack = {
                page = if (setupOrigin == "first" && !hasLock) "choose" else "home"
            },
            onSave = { pin ->
                viewModel.setPin(pin) { finishSetup() }
            },
        )
        "pattern" -> SecurityPatternPage(
            onBack = {
                page = if (setupOrigin == "first" && !hasLock) "choose" else "home"
            },
            onSave = { dots ->
                viewModel.setPattern(dots) { finishSetup() }
            },
        )
        else -> when {
            hasLock && !unlocked -> SecurityGate(
                usePattern = usesPattern,
                pinHash = prefs.pinHash,
                patternHash = prefs.patternHash,
                onBack = onBack,
                verifyPin = viewModel::verifyPin,
                verifyPattern = viewModel::verifyPattern,
                onUnlocked = { unlocked = true },
            )
            !hasLock -> SecurityLockedOutHome(
                onBack = onBack,
                onDeleteActive = { confirmActive = true },
                onDeleteAll = { confirmAll = true },
                onSetPassword = { page = "choose" },
            )
            else -> SecurityUnlockedPage(
                prefs = prefs,
                usesPattern = usesPattern,
                onBack = onBack,
                onDeleteActive = { confirmActive = true },
                onDeleteAll = { confirmAll = true },
                onChangePassword = {
                    setupOrigin = "change"
                    page = if (usesPattern) "pattern" else "pin"
                },
                onRemovePassword = { confirmRemove = true },
                onSwitchMethod = {
                    setupOrigin = "switch"
                    page = if (usesPattern) "pin" else "pattern"
                    viewModel.clearLock()
                },
                onWidgetMinutes = viewModel::setWidgetUnlockDurationMinutes,
                onFlagSecure = viewModel::setFlagSecure,
                onAutoLock = viewModel::setAutoLockTimeout,
            )
        }
    }

    if (confirmActive) {
        SecurityConfirmDialog(
            title = stringResource(R.string.security_delete_active_title),
            body = stringResource(R.string.security_delete_active_body),
            confirmLabel = stringResource(R.string.confirm_delete),
            onDismiss = { confirmActive = false },
            onConfirm = {
                confirmActive = false
                viewModel.deleteActiveProfileData()
            },
        )
    }
    if (confirmAll) {
        SecurityConfirmDialog(
            title = stringResource(R.string.security_delete_all_title),
            body = stringResource(R.string.security_delete_all_body),
            confirmLabel = stringResource(R.string.confirm_delete),
            onDismiss = { confirmAll = false },
            onConfirm = {
                confirmAll = false
                viewModel.deleteAllProfilesData()
            },
        )
    }
    if (confirmRemove) {
        SecurityConfirmDialog(
            title = stringResource(R.string.security_remove_title),
            body = stringResource(R.string.security_remove_body),
            confirmLabel = stringResource(R.string.confirm),
            onDismiss = { confirmRemove = false },
            onConfirm = {
                confirmRemove = false
                unlocked = false
                page = "home"
                viewModel.clearLock()
            },
        )
    }
}

@Composable
private fun SecurityFrame(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    centered: Boolean = false,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance + 12.dp),
        ) {
            SettingsPageHeader(title = title, subtitle = subtitle, onBack = onBack)
            if (centered) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = { content() },
                )
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = { content() },
                )
            }
        }
    }
}

@Composable
private fun SecurityWideButton(label: String, filled: Boolean, onClick: () -> Unit) {
    CompactChip(
        label = label,
        filled = filled,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SecurityLockedOutHome(
    onBack: () -> Unit,
    onDeleteActive: () -> Unit,
    onDeleteAll: () -> Unit,
    onSetPassword: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        SettingsPageHeader(
            title = stringResource(R.string.me_privacy),
            onBack = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp)
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp),
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SecurityWideButton(stringResource(R.string.security_delete_active_data), filled = false, onClick = onDeleteActive)
            SecurityWideButton(stringResource(R.string.security_delete_all_data), filled = false, onClick = onDeleteAll)
            SecurityWideButton(stringResource(R.string.security_set_password), filled = true, onClick = onSetPassword)
        }
    }
}

@Composable
private fun SecurityChoosePage(onBack: () -> Unit, onPin: () -> Unit, onPattern: () -> Unit) {
    SecurityFrame(
        title = stringResource(R.string.security_set_password),
        subtitle = stringResource(R.string.security_choose_method),
        onBack = onBack,
        centered = true,
    ) {
        SecurityWideButton(stringResource(R.string.lock_mode_pin), filled = true, onClick = onPin)
        SecurityWideButton(stringResource(R.string.lock_mode_pattern), filled = false, onClick = onPattern)
    }
}

@Composable
private fun SecurityPinPage(onBack: () -> Unit, onSave: (String) -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    val colors = LocalLifePlusColors.current
    SecurityFrame(
        title = stringResource(R.string.lock_mode_pin),
        subtitle = stringResource(R.string.security_pin_rules),
        onBack = onBack,
    ) {
        LifeText(stringResource(R.string.security_pin_field), LifePlusType.caption, muted = true)
        SecuritySecretField(password) { password = it }
        LifeText(stringResource(R.string.security_pin_confirm_field), LifePlusType.caption, muted = true)
        SecuritySecretField(confirm) { confirm = it }
        SecurityWideButton(stringResource(R.string.security_set_pin), filled = true, onClick = {
            when {
                password.length != 6 || confirm.length != 6 -> error = "length"
                password != confirm -> {
                    password = ""
                    confirm = ""
                    error = "mismatch"
                }
                else -> onSave(password)
            }
        })
        if (error == "length") {
            LifeText(stringResource(R.string.security_pin_rules), LifePlusType.caption, color = colors.ridge)
        } else if (error == "mismatch") {
            LifeText(stringResource(R.string.security_pin_mismatch), LifePlusType.caption, color = colors.ridge)
        }
    }
}

@Composable
private fun SecuritySecretField(value: String, onValue: (String) -> Unit) {
    val colors = LocalLifePlusColors.current
    BasicTextField(
        value = value,
        onValueChange = { next ->
            if (next.length <= 6 && next.all { it.isDigit() }) onValue(next)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (colors.isDarkUi()) Color(0xFF2A2440) else Color.White.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        textStyle = LifePlusType.body.copy(color = colors.ink),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
}

@Composable
private fun SecurityPatternPage(onBack: () -> Unit, onSave: (List<Int>) -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    var first by rememberSaveable { mutableStateOf("") }
    var mismatch by rememberSaveable { mutableStateOf(false) }
    val colors = LocalLifePlusColors.current
    SecurityFrame(
        title = stringResource(R.string.lock_mode_pattern),
        subtitle = stringResource(R.string.security_pattern_body),
        onBack = onBack,
        centered = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) { i ->
                Box(
                    Modifier
                        .size(width = if (i == step) 28.dp else 10.dp, height = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (i <= step) colors.sun else colors.ink.copy(alpha = 0.18f)),
                )
            }
        }
        LifeText(
            stringResource(if (step == 0) R.string.security_pattern_step_draw else R.string.security_pattern_step_confirm),
            LifePlusType.section,
        )
        LifeText(
            if (mismatch) {
                stringResource(R.string.security_pattern_mismatch)
            } else if (step == 0) {
                stringResource(R.string.security_pattern_draw)
            } else {
                stringResource(R.string.security_pattern_confirm)
            },
            LifePlusType.caption,
            muted = !mismatch,
            color = if (mismatch) PatternErrorColor else null,
        )
        PatternLockPad(
            minPoints = 4,
            onPatternComplete = { dots ->
                if (step == 0) {
                    first = dots.joinToString(",")
                    step = 1
                    mismatch = false
                    true
                } else {
                    val saved = first.split(',').mapNotNull { it.toIntOrNull() }
                    if (saved == dots) {
                        onSave(dots)
                        true
                    } else {
                        first = ""
                        step = 0
                        mismatch = true
                        false
                    }
                }
            },
        )
        if (step == 1) {
            CompactChip(
                label = stringResource(R.string.security_pattern_redraw),
                filled = false,
                onClick = {
                    first = ""
                    step = 0
                    mismatch = false
                },
                compact = true,
            )
        }
    }
}

@Composable
private fun SecurityGate(
    usePattern: Boolean,
    pinHash: String?,
    patternHash: String?,
    onBack: () -> Unit,
    verifyPin: (String, String) -> Boolean,
    verifyPattern: (List<Int>, String) -> Boolean,
    onUnlocked: () -> Unit,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    val colors = LocalLifePlusColors.current
    SecurityFrame(
        title = stringResource(R.string.me_privacy),
        subtitle = stringResource(R.string.security_unlock_body),
        onBack = onBack,
        centered = true,
    ) {
        if (error) {
            LifeText(
                stringResource(if (usePattern) R.string.lock_pattern_wrong else R.string.lock_wrong),
                LifePlusType.caption,
                color = colors.ridge,
            )
        }
        if (usePattern && patternHash != null) {
            PatternLockPad(
                minPoints = 4,
                onPatternComplete = { dots ->
                    if (verifyPattern(dots, patternHash)) {
                        onUnlocked()
                        true
                    } else {
                        error = true
                        false
                    }
                },
            )
        } else if (pinHash != null) {
            SecuritySecretField(pin) { next ->
                pin = next
                error = false
                if (next.length == 6) {
                    if (verifyPin(next, pinHash)) onUnlocked() else {
                        pin = ""
                        error = true
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityUnlockedPage(
    prefs: UserPreferences,
    usesPattern: Boolean,
    onBack: () -> Unit,
    onDeleteActive: () -> Unit,
    onDeleteAll: () -> Unit,
    onChangePassword: () -> Unit,
    onRemovePassword: () -> Unit,
    onSwitchMethod: () -> Unit,
    onWidgetMinutes: (Int) -> Unit,
    onFlagSecure: (Boolean) -> Unit,
    onAutoLock: (Int) -> Unit,
) {
    SecurityFrame(
        title = stringResource(R.string.me_privacy),
        subtitle = stringResource(R.string.me_privacy_body),
        onBack = onBack,
    ) {
        SecurityWideButton(stringResource(R.string.security_delete_active_data), filled = false, onClick = onDeleteActive)
        SecurityWideButton(stringResource(R.string.security_delete_all_data), filled = false, onClick = onDeleteAll)
        SecurityWideButton(stringResource(R.string.security_change_password), filled = true, onClick = onChangePassword)
        SecurityWideButton(stringResource(R.string.security_remove_password), filled = false, onClick = onRemovePassword)
        SecurityWideButton(
            label = stringResource(
                if (usesPattern) R.string.security_switch_to_pin else R.string.security_switch_to_pattern,
            ),
            filled = false,
            onClick = onSwitchMethod,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(22.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(stringResource(R.string.security_widget_unlock), LifePlusType.section)
            DurationChoiceRow(
                options = listOf(1, 2, 5, 10).map { min ->
                    DurationChoice("${min}m", prefs.widgetUnlockDurationMinutes == min) { onWidgetMinutes(min) }
                },
            )
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LifeText(stringResource(R.string.security_flag_secure), LifePlusType.section)
                GlossyButtonSurface(
                    onClick = { onFlagSecure(!prefs.flagSecure) },
                    modifier = Modifier.fillMaxWidth(),
                    filled = prefs.flagSecure,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    contentDescription = stringResource(R.string.security_switch),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        LifeText(
                            stringResource(R.string.security_switch),
                            LifePlusType.label,
                            color = glossyButtonInk(prefs.flagSecure),
                        )
                        PrivacySwitch(checked = prefs.flagSecure)
                    }
                }
            }
            LifeText(stringResource(R.string.security_auto_lock), LifePlusType.section)
            DurationChoiceRow(
                options = listOf(0, 1, 5, 15).map { min ->
                    DurationChoice(
                        label = if (min == 0) stringResource(R.string.auto_lock_off) else "${min}m",
                        selected = prefs.autoLockTimeoutMinutes == min,
                        onClick = { onAutoLock(min) },
                    )
                },
            )
        }
    }
}

private data class DurationChoice(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun DurationChoiceRow(options: List<DurationChoice>) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            CompactChip(
                label = option.label,
                filled = option.selected,
                onClick = option.onClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PrivacySwitch(checked: Boolean) {
    // The whole row handles the tap; the switch only shows the state.
    LiquidToggle(checked = checked, onCheckedChange = null)
}

@Composable
private fun SecurityConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .popupScrim()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(0.92f)
                    .popupCard(RoundedCornerShape(28.dp))
                    .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LifeText(title, LifePlusType.section)
                LifeText(body, LifePlusType.body, muted = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip(
                        label = stringResource(R.string.cancel),
                        filled = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    CompactChip(
                        label = confirmLabel,
                        filled = true,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun ProfilesScreen(
    onBack: () -> Unit,
    onEditActive: () -> Unit = {},
    viewModel: MeSettingsViewModel = hiltViewModel(),
) {
    MeScaffold(
        title = stringResource(R.string.me_profile),
        subtitle = stringResource(R.string.me_profile_body),
        onBack = onBack,
    ) {
        val profiles by viewModel.profiles.collectAsStateWithLifecycle()
        val activeId by viewModel.activeProfileId.collectAsStateWithLifecycle()
        var newName by rememberSaveable { mutableStateOf("") }
        profiles.forEach { profile ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clickable { viewModel.switchProfile(profile.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LifeText(profile.name, LifePlusType.section, modifier = Modifier.weight(1f))
                if (profile.id == activeId) {
                    LifeText(stringResource(R.string.profile_active), LifePlusType.caption, muted = true)
                }
            }
        }
        BasicTextField(
            value = newName,
            onValueChange = { newName = it },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            textStyle = LifePlusType.body.copy(color = LocalLifePlusColors.current.ink),
        )
        CompactChip(
            label = stringResource(R.string.profile_create),
            filled = true,
            onClick = {
                if (newName.isNotBlank()) {
                    viewModel.createProfile(newName)
                    newName = ""
                }
            },
            modifier = Modifier.padding(top = 8.dp),
        )
        CompactChip(
            label = stringResource(R.string.profile_edit_details),
            filled = false,
            onClick = onEditActive,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun RemindersScreen(onBack: () -> Unit, viewModel: MeSettingsViewModel = hiltViewModel()) {
    val profileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val items by viewModel.enabledItems(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val goalMetIds by viewModel.goalMetItemIds(profileId).collectAsStateWithLifecycle(initialValue = emptySet())
    var label by rememberSaveable { mutableStateOf("") }
    var weekdayMask by rememberSaveable { mutableStateOf(127) }
    var newHour by rememberSaveable { mutableStateOf(9) }
    var newMinute by rememberSaveable { mutableStateOf(0) }
    var selectedItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val linkedId = selectedItemId?.takeIf { id -> items.any { it.id == id } } ?: items.firstOrNull()?.id
    val context = LocalContext.current
    // What can stop reminders from appearing; re-checked whenever the screen resumes.
    var notificationsOn by remember { mutableStateOf(reminderNotificationsOn(context)) }
    var exactOn by remember { mutableStateOf(viewModel.exactAlarmsAllowed()) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notificationsOn = reminderNotificationsOn(context)
                val exact = viewModel.exactAlarmsAllowed()
                if (exact && !exactOn) viewModel.rescheduleReminders()
                exactOn = exact
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val requestNotifications = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted -> notificationsOn = granted && reminderNotificationsOn(context) }
    val askNotifications = {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsPageHeader(
                title = stringResource(R.string.me_reminders),
                subtitle = stringResource(R.string.me_reminders_body),
                onBack = onBack,
            )
            if (!notificationsOn || !exactOn) {
                ReminderStatusCard(
                    notificationsOn = notificationsOn,
                    exactOn = exactOn,
                    onAllowNotifications = askNotifications,
                    onAllowExact = {
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                        .setData(android.net.Uri.parse("package:${context.packageName}")),
                                )
                            }
                        }
                    },
                )
            }
            Column(
                Modifier.fillMaxWidth().glassSurface(22.dp).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReminderSwitchRow(
                    iconKey = "moon",
                    label = stringResource(R.string.reminder_quiet_hours),
                    checked = prefs.quietHoursEnabled,
                    onClick = {
                        viewModel.setQuietHours(
                            !prefs.quietHoursEnabled,
                            prefs.quietHoursStartMinute,
                            prefs.quietHoursEndMinute,
                        )
                    },
                )
                ReminderSwitchRow(
                    iconKey = "check",
                    label = stringResource(R.string.reminder_skip_goal_met),
                    checked = prefs.skipReminderWhenGoalMet,
                    onClick = { viewModel.setSkipReminderWhenGoalMet(!prefs.skipReminderWhenGoalMet) },
                )
            }
            LifeText(stringResource(R.string.reminder_yours), LifePlusType.section)
            if (reminders.isEmpty()) {
                LifeText(stringResource(R.string.reminder_empty), LifePlusType.body, muted = true)
            }
            reminders.forEachIndexed { reminderIndex, reminder ->
                key(reminder.id) { OnScreen(placeholderHeight = 180.dp, eager = reminderIndex < 3) { ReminderRowEditor(
                    reminder = reminder,
                    items = items,
                    quietToday = prefs.skipReminderWhenGoalMet &&
                        reminder.itemId != null && reminder.itemId in goalMetIds &&
                        com.health.lifeplus.reminder.ReminderDelivery.weekdayAllowed(reminder),
                    onUpdate = { viewModel.updateReminder(it) },
                    onDelete = { viewModel.deleteReminder(profileId, reminder.id) },
                    onWeekdays = { mask -> viewModel.updateReminderWeekdays(reminder, mask) },
                ) } }
            }
            OnScreen(placeholderHeight = 420.dp) { Column(
                Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LifeText(stringResource(R.string.reminder_new), LifePlusType.section)
                ReminderNameField(value = label, onValueChange = { label = it })
                LifeText(stringResource(R.string.reminder_linked_item), LifePlusType.caption, muted = true)
                if (items.isEmpty()) {
                    LifeText(stringResource(R.string.reminder_no_items), LifePlusType.body, muted = true)
                } else {
                    LinkedItemPicker(
                        items = items,
                        selectedId = linkedId,
                        onSelect = { selectedItemId = it },
                    )
                }
                ReminderTimeEditor(hour = newHour, minute = newMinute) { hour, minute ->
                    newHour = hour
                    newMinute = minute
                }
                WeekdayMaskEditor(weekdayMask) { weekdayMask = it }
                CompactChip(
                    label = stringResource(R.string.reminder_add),
                    filled = true,
                    onClick = {
                        if (label.isNotBlank()) {
                            if (!notificationsOn) askNotifications()
                            viewModel.addReminder(
                                profileId,
                                label.trim(),
                                linkedId,
                                newHour,
                                newMinute,
                                weekdayMask,
                            )
                            label = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } }
        }
    }
}

private fun reminderNotificationsOn(context: android.content.Context): Boolean =
    androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()

/** Explains what is blocking reminders and opens the right system setting. */
@Composable
private fun ReminderStatusCard(
    notificationsOn: Boolean,
    exactOn: Boolean,
    onAllowNotifications: () -> Unit,
    onAllowExact: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .border(1.dp, Color(0xFFE8892E).copy(alpha = 0.7f), androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!notificationsOn) {
            LifeText(stringResource(R.string.reminder_notifications_off), LifePlusType.body)
            CompactChip(
                label = stringResource(R.string.reminder_allow_notifications),
                filled = true,
                onClick = onAllowNotifications,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!exactOn) {
            LifeText(stringResource(R.string.reminder_exact_off), LifePlusType.body, muted = notificationsOn.not())
            CompactChip(
                label = stringResource(R.string.reminder_allow_exact),
                filled = notificationsOn,
                onClick = onAllowExact,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun BackupScreen(onBack: () -> Unit, viewModel: MeSettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalLifePlusColors.current
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    var passphrase by rememberSaveable { mutableStateOf("") }
    var pendingProfileIds by rememberSaveable { mutableStateOf("") }
    var exportKind by rememberSaveable { mutableStateOf("json") }
    var importKind by rememberSaveable { mutableStateOf("json") }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var checkedCsv by rememberSaveable { mutableStateOf("") }
    val checkedIds = checkedCsv.split(',').mapNotNull { it.toLongOrNull() }.toSet()
    var working by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    var statusOk by rememberSaveable { mutableStateOf(true) }
    val savedText = stringResource(R.string.backup_export_done)
    val importedText = stringResource(R.string.backup_import_done)
    val passphraseRequired = stringResource(R.string.backup_passphrase_required)
    val noProfiles = stringResource(R.string.backup_no_profiles)
    val noneSelected = stringResource(R.string.backup_none_selected)

    fun selectedIds(): Set<Long> = pendingProfileIds.split(',').mapNotNull { it.toLongOrNull() }.toSet()

    fun runBackup(okMessage: String, block: suspend () -> Unit) {
        if (working) return
        working = true
        status = ""
        scope.launch {
            val result = runCatching { block() }
            working = false
            statusOk = result.isSuccess
            status = result.fold(
                onSuccess = { okMessage },
                onFailure = { backupErrorText(context, it) },
            )
        }
    }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup(savedText) { viewModel.exportJson(uri, context, selectedIds()) }
    }
    val exportEncrypted = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            runBackup(savedText) {
                viewModel.exportEncrypted(uri, context, passphrase.toCharArray(), selectedIds())
            }
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runBackup(savedText) { viewModel.exportCsv(uri, context, selectedIds()) }
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup(importedText) { viewModel.importJson(uri, context) }
    }
    val importEncryptedPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runBackup(importedText) { viewModel.importEncrypted(uri, context, passphrase.toCharArray()) }
        }
    }

    fun beginExport(kind: String) {
        if (working) return
        if (kind == "encrypted" && passphrase.isBlank()) {
            statusOk = false
            status = passphraseRequired
            return
        }
        if (profiles.isEmpty()) {
            statusOk = false
            status = noProfiles
            return
        }
        exportKind = kind
        checkedCsv = profiles.joinToString(",") { it.id.toString() }
        showExportDialog = true
    }

    fun beginImport(kind: String) {
        if (working) return
        if (kind == "encrypted" && passphrase.isBlank()) {
            statusOk = false
            status = passphraseRequired
            return
        }
        importKind = kind
        showImportDialog = true
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance + 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsPageHeader(
                title = stringResource(R.string.backup_title),
                subtitle = stringResource(R.string.backup_body),
                onBack = onBack,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(22.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LifeText(stringResource(R.string.backup_passphrase_label), LifePlusType.caption, muted = true)
                BasicTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (colors.isDarkUi()) Color(0xFF2A2440) else Color.White.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    textStyle = LifePlusType.body.copy(color = colors.ink),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    decorationBox = { inner ->
                        Box {
                            if (passphrase.isEmpty()) {
                                LifeText(
                                    stringResource(R.string.backup_passphrase_hint),
                                    LifePlusType.body,
                                    muted = true,
                                )
                            }
                            inner()
                        }
                    },
                )

                LifeText(stringResource(R.string.backup_export_action), LifePlusType.section)
                BackupActionButton(
                    iconRes = R.drawable.ic_export,
                    label = stringResource(R.string.backup_export_json),
                    filled = true,
                    enabled = !working,
                    onClick = { beginExport("json") },
                )
                BackupActionButton(
                    iconRes = R.drawable.ic_export,
                    label = stringResource(R.string.backup_export_encrypted),
                    filled = false,
                    enabled = !working,
                    onClick = { beginExport("encrypted") },
                )
                BackupActionButton(
                    iconRes = R.drawable.ic_export,
                    label = stringResource(R.string.backup_export_csv),
                    filled = false,
                    enabled = !working,
                    onClick = { beginExport("csv") },
                )

                LifeText(stringResource(R.string.backup_section_import), LifePlusType.section)
                BackupActionButton(
                    iconRes = R.drawable.ic_import,
                    label = stringResource(R.string.backup_import_json),
                    filled = false,
                    enabled = !working,
                    onClick = { beginImport("json") },
                )
                BackupActionButton(
                    iconRes = R.drawable.ic_import,
                    label = stringResource(R.string.backup_import_encrypted),
                    filled = false,
                    enabled = !working,
                    onClick = { beginImport("encrypted") },
                )
                LifeText(
                    stringResource(R.string.backup_import_encrypted_hint),
                    LifePlusType.caption,
                    muted = true,
                )
                if (working) {
                    LifeText(stringResource(R.string.backup_working), LifePlusType.caption, muted = true)
                } else if (status.isNotEmpty()) {
                    LifeText(
                        status,
                        LifePlusType.caption,
                        color = if (statusOk) colors.positive else colors.ridge,
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        ProfileExportDialog(
            profiles = profiles,
            checked = checkedIds,
            warnUnencrypted = exportKind == "json",
            onToggle = { id ->
                val next = if (id in checkedIds) checkedIds - id else checkedIds + id
                checkedCsv = next.joinToString(",")
            },
            onSetAll = { selectAll ->
                checkedCsv = if (selectAll) profiles.joinToString(",") { it.id.toString() } else ""
            },
            onDismiss = { showExportDialog = false },
            onExport = {
                if (checkedIds.isEmpty()) {
                    statusOk = false
                    status = noneSelected
                    return@ProfileExportDialog
                }
                pendingProfileIds = checkedIds.joinToString(",")
                showExportDialog = false
                when (exportKind) {
                    "encrypted" -> exportEncrypted.launch("lifeplus-backup.lpbk")
                    "csv" -> exportCsv.launch("lifeplus-records.csv")
                    else -> exportJson.launch("lifeplus-backup.json")
                }
            },
        )
    }
    if (showImportDialog) {
        ImportReplaceDialog(
            onDismiss = { showImportDialog = false },
            onConfirm = {
                showImportDialog = false
                if (importKind == "encrypted") {
                    importEncryptedPicker.launch(arrayOf("application/octet-stream", "*/*"))
                } else {
                    importJson.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            },
        )
    }
}

@Composable
private fun BackupActionButton(
    iconRes: Int,
    label: String,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tint = when {
        !enabled -> LocalLifePlusColors.current.muted
        else -> glossyButtonInk(filled)
    }
    GlossyButtonSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        filled = filled,
        enabled = enabled,
        minHeight = 48.dp,
        contentDescription = label,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                colorFilter = ColorFilter.tint(tint),
            )
            LifeText(label, LifePlusType.label, color = tint)
        }
    }
}

@Composable
private fun ProfileExportDialog(
    profiles: List<ProfileEntity>,
    checked: Set<Long>,
    warnUnencrypted: Boolean,
    onToggle: (Long) -> Unit,
    onSetAll: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .popupScrim()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .popupCard(RoundedCornerShape(28.dp))
                    .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LifeText(stringResource(R.string.backup_choose_profiles), LifePlusType.section)
                LifeText(stringResource(R.string.backup_choose_profiles_body), LifePlusType.body, muted = true)
                if (warnUnencrypted) {
                    LifeText(
                        stringResource(R.string.backup_export_unencrypted_note),
                        LifePlusType.caption,
                        color = colors.ridge,
                    )
                }
                CompactChip(
                    label = stringResource(
                        if (checked.size == profiles.size && profiles.isNotEmpty()) {
                            R.string.backup_select_none
                        } else {
                            R.string.backup_select_all
                        },
                    ),
                    filled = false,
                    onClick = { onSetAll(checked.size != profiles.size) },
                    compact = true,
                )
                profiles.forEach { profile ->
                    ProfileCheckRow(
                        name = profile.name,
                        checked = profile.id in checked,
                        onClick = { onToggle(profile.id) },
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip(
                        label = stringResource(R.string.cancel),
                        filled = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    CompactChip(
                        label = stringResource(R.string.backup_export_action),
                        filled = true,
                        onClick = onExport,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileCheckRow(name: String, checked: Boolean, onClick: () -> Unit) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) Color(0xFF2A2440) else Color.White.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) colors.sun else Color.Transparent)
                .border(1.5.dp, if (checked) colors.sun else colors.muted, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                LifeText("✓", LifePlusType.caption, color = colors.onSun)
            }
        }
        LifeText(name, LifePlusType.label)
    }
}

@Composable
private fun ImportReplaceDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val colors = LocalLifePlusColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .popupScrim()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(0.92f)
                    .popupCard(RoundedCornerShape(28.dp))
                    .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LifeText(stringResource(R.string.backup_import_confirm_title), LifePlusType.section)
                LifeText(stringResource(R.string.backup_import_confirm_body), LifePlusType.body, muted = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip(
                        label = stringResource(R.string.cancel),
                        filled = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    CompactChip(
                        label = stringResource(R.string.backup_import_continue),
                        filled = true,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun backupErrorText(context: android.content.Context, error: Throwable): String {
    return when (error) {
        is BackupPassphraseException -> com.health.lifeplus.data.text.AppText.string(context, R.string.backup_bad_passphrase)
        is BackupFormatException -> when {
            error.message?.contains("No profiles", ignoreCase = true) == true ->
                com.health.lifeplus.data.text.AppText.string(context, R.string.backup_none_selected)
            error.message?.contains("Unsupported", ignoreCase = true) == true ->
                com.health.lifeplus.data.text.AppText.string(context, R.string.backup_bad_file)
            else -> com.health.lifeplus.data.text.AppText.string(context, R.string.backup_bad_file)
        }
        else -> com.health.lifeplus.data.text.AppText.string(context, R.string.backup_failed, error.message ?: error.javaClass.simpleName)
    }
}

@Composable
private fun MeScaffold(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
        ) {
            SettingsPageHeader(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp), content = { content() })
        }
    }
}


@Composable
fun WidgetDesignerMeScreen(onBack: () -> Unit) {
    WidgetDesignerScreen(onBack = onBack)
}

@Composable
private fun ReminderNameField(value: String, onValueChange: (String) -> Unit) {
    val colors = LocalLifePlusColors.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (colors.isDarkUi()) Color(0xFF2A2440) else Color.White)
            .border(1.dp, colors.sun.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        textStyle = LifePlusType.body.copy(color = colors.ink),
        singleLine = true,
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    LifeText(stringResource(R.string.reminder_name_hint), LifePlusType.body, muted = true)
                }
                inner()
            }
        },
    )
}

@Composable
private fun ReminderSwitchRow(
    iconKey: String,
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    GlossyButtonSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        filled = checked,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        contentDescription = label,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BrandIcon(iconKey, Modifier.size(28.dp), contentDescription = label)
            LifeText(
                label,
                LifePlusType.label,
                color = glossyButtonInk(checked),
                modifier = Modifier.weight(1f),
            )
            ReminderKnob(checked)
        }
    }
}

@Composable
private fun ReminderKnob(checked: Boolean) {
    // The whole row handles the tap; the switch only shows the state.
    LiquidToggle(checked = checked, onCheckedChange = null)
}

@Composable
private fun LinkedItemPicker(
    items: List<TrackingItemEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            LinkedItemChip(
                item = item,
                selected = item.id == selectedId,
                onClick = { onSelect(item.id) },
            )
        }
    }
}

@Composable
private fun LinkedItemChip(
    item: TrackingItemEntity,
    selected: Boolean,
    onClick: () -> Unit,
) {
    GlossyButtonSurface(
        onClick = onClick,
        modifier = Modifier.width(88.dp),
        filled = selected,
        shape = RoundedCornerShape(18.dp),
        minHeight = 108.dp,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        contentDescription = item.title,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HabitOrb(
                iconKey = item.iconKey,
                tint = itemColor(item.colorKey),
                diameter = 52.dp,
                selected = selected,
            )
            LifeText(
                item.title,
                LifePlusType.caption.copy(textAlign = TextAlign.Center),
                color = glossyButtonInk(selected),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun ReminderTimeEditor(hour: Int, minute: Int, onChange: (Int, Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BrandIcon("clock", Modifier.size(22.dp))
            LifeText(stringResource(R.string.reminder_time_label), LifePlusType.section)
            LifeText(
                stringResource(R.string.reminder_time_format, hour, minute),
                LifePlusType.section,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeDial(
                caption = stringResource(R.string.reminder_hour),
                value = hour,
                onDown = { onChange((hour + 23) % 24, minute) },
                onUp = { onChange((hour + 1) % 24, minute) },
                modifier = Modifier.weight(1f),
            )
            TimeDial(
                caption = stringResource(R.string.reminder_minute),
                value = minute,
                onDown = { onChange(hour, (minute + 59) % 60) },
                onUp = { onChange(hour, (minute + 1) % 60) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TimeDial(
    caption: String,
    value: Int,
    onDown: () -> Unit,
    onUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (colors.isDarkUi()) Color(0xFF2A2440) else Color.White)
            .border(1.dp, colors.sun.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LifeText(caption, LifePlusType.caption, muted = true)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DialButton("−", onDown)
            LifeText("%02d".format(value), LifePlusType.section)
            DialButton("+", onUp)
        }
    }
}

@Composable
private fun DialButton(label: String, onClick: () -> Unit) {
    GlossyButtonSurface(
        onClick = onClick,
        filled = true,
        compact = true,
        modifier = Modifier.size(36.dp),
        shape = RoundedCornerShape(12.dp),
        minHeight = 36.dp,
        contentPadding = PaddingValues(0.dp),
        contentDescription = label,
    ) {
        LifeText(label, LifePlusType.section, color = glossyButtonInk(true))
    }
}

@Composable
private fun ReminderRowEditor(
    reminder: ReminderEntity,
    items: List<TrackingItemEntity>,
    quietToday: Boolean,
    onUpdate: (ReminderEntity) -> Unit,
    onDelete: () -> Unit,
    onWeekdays: (Int) -> Unit,
) {
    var hour by rememberSaveable(reminder.id) { mutableStateOf(reminder.hour) }
    var minute by rememberSaveable(reminder.id) { mutableStateOf(reminder.minute) }
    var itemId by rememberSaveable(reminder.id) { mutableStateOf(reminder.itemId) }
    val linked = items.firstOrNull { it.id == itemId }
    Column(
        Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HabitOrb(
                iconKey = linked?.iconKey ?: "clock",
                tint = itemColor(linked?.colorKey ?: "coffee"),
                diameter = 40.dp,
                selected = true,
            )
            Column(Modifier.weight(1f)) {
                LifeText(reminder.label, LifePlusType.section)
                LifeText(stringResource(R.string.reminder_time_format, hour, minute), LifePlusType.caption, muted = true)
                val nextAt = remember(hour, minute, reminder.weekdayMask) {
                    com.health.lifeplus.reminder.ReminderDelivery.nextTrigger(hour, minute, reminder.weekdayMask)
                }
                if (nextAt != null) {
                    LifeText(
                        stringResource(
                            R.string.reminder_next,
                            nextAt.format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d · HH:mm", java.util.Locale.getDefault())),
                        ),
                        LifePlusType.caption,
                        color = LocalLifePlusColors.current.positive,
                    )
                }
                if (quietToday) {
                    LifeText(
                        stringResource(R.string.reminder_quiet_goal_met),
                        LifePlusType.caption,
                        color = LocalLifePlusColors.current.sun,
                    )
                }
            }
            CompactChip(label = stringResource(R.string.delete), filled = false, onClick = onDelete)
        }
        ReminderTimeEditor(hour, minute) { nextHour, nextMinute ->
            hour = nextHour
            minute = nextMinute
            onUpdate(reminder.copy(hour = nextHour, minute = nextMinute, itemId = itemId))
        }
        LifeText(stringResource(R.string.reminder_linked_item), LifePlusType.caption, muted = true)
        if (items.isEmpty()) {
            LifeText(stringResource(R.string.reminder_no_items), LifePlusType.body, muted = true)
        } else {
            LinkedItemPicker(items, itemId) { id ->
                itemId = id
                onUpdate(reminder.copy(hour = hour, minute = minute, itemId = id))
            }
        }
        WeekdayMaskEditor(if (reminder.weekdayMask and 0x7F == 0) 0x7F else reminder.weekdayMask, onWeekdays)
    }
}

@Composable
private fun WeekdayMaskEditor(mask: Int, onChange: (Int) -> Unit) {
    val days = java.time.DayOfWeek.entries.map {
        it.getDisplayName(java.time.format.TextStyle.SHORT, com.health.lifeplus.data.text.AppText.current.locale)
    }
    val all = mask and 0x7F == 0x7F
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // "Every day" ticks or clears all seven (clearing keeps today so it can still ring).
        DayCheckRow(
            label = stringResource(R.string.reminder_every_day),
            checked = all,
            onClick = {
                val today = 1 shl (java.time.LocalDate.now().dayOfWeek.value - 1)
                onChange(if (all) today else 0x7F)
            },
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            days.forEachIndexed { index, label ->
                val bit = 1 shl index
                val on = mask and bit != 0
                DayCheckBox(
                    label = label,
                    checked = on,
                    onClick = {
                        val next = if (on) mask and bit.inv() else mask or bit
                        // Keep at least one day: a reminder with no days would never ring.
                        if (next and 0x7F != 0) onChange(next)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DayCheckRow(label: String, checked: Boolean, onClick: () -> Unit) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label; selected = checked }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DayCheckMark(checked)
        LifeText(label, LifePlusType.label, color = if (checked) colors.ink else colors.muted)
    }
}

/** One weekday: a clear checkbox with the day name under it. */
@Composable
private fun DayCheckBox(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label; selected = checked }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DayCheckMark(checked)
        LifeText(
            label,
            LifePlusType.caption,
            color = if (checked) colors.ink else colors.muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun DayCheckMark(checked: Boolean) {
    val colors = LocalLifePlusColors.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .size(24.dp)
            .clip(shape)
            .background(if (checked) colors.sun else Color.White.copy(alpha = if (colors.isDarkUi()) 0.10f else 0.6f))
            .border(1.5.dp, if (checked) colors.sun else colors.muted.copy(alpha = 0.6f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) LifeText("✓", LifePlusType.label, color = colors.onSun)
    }
}
