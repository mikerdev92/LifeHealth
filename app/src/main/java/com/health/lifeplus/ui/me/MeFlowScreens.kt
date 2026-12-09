package com.health.lifeplus.ui.me

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.ItemsRepository
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.data.preferences.LockCredentialKind
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.data.preferences.ThemeMode
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.dashboard.CompactChip
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.SettingsPageHeader
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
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
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.preferences.UserPreferences
import com.health.lifeplus.reminder.ReminderScheduler
import com.health.lifeplus.security.PinManager
import com.health.lifeplus.security.signPattern
import com.health.lifeplus.security.verifyPattern
import com.health.lifeplus.ui.lock.PatternLockPad
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MeSettingsViewModel @Inject constructor(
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

    fun enabledItems(profileId: Long) = itemsRepository.observeEnabled(profileId)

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

    fun deleteReminder(profileId: Long, id: Long) = viewModelScope.launch {
        scheduler.cancel(id)
        remindersRepository.delete(profileId, id)
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            preferences.setPinHash(pinManager.signPin(pin))
            preferences.setLockCredentialKind(LockCredentialKind.PIN)
        }
    }

    fun clearPin() {
        viewModelScope.launch { preferences.setPinHash(null) }
    }

    fun setPattern(dots: List<Int>) {
        viewModelScope.launch {
            preferences.setPatternHash(pinManager.signPattern(dots))
            preferences.setLockCredentialKind(LockCredentialKind.PATTERN)
        }
    }

    fun clearPattern() {
        viewModelScope.launch { preferences.setPatternHash(null) }
    }

    fun setLockCredentialKind(kind: LockCredentialKind) =
        viewModelScope.launch { preferences.setLockCredentialKind(kind) }

    fun setWidgetUnlockDurationMinutes(minutes: Int) =
        viewModelScope.launch { preferences.setWidgetUnlockDurationMinutes(minutes) }

    fun verifyPin(pin: String, hash: String) = pinManager.verifyPin(pin, hash)

    fun verifyPattern(dots: List<Int>, hash: String) = pinManager.verifyPattern(dots, hash)

    fun usageAccessSettingsIntent() = usageStatsSyncRepository.usageAccessSettingsIntent()

    suspend fun exportJson(uri: Uri, context: android.content.Context) {
        context.contentResolver.openOutputStream(uri)?.use { backupRepository.exportJsonV1(it) }
    }

    suspend fun importJson(uri: Uri, context: android.content.Context, merge: Boolean) {
        context.contentResolver.openInputStream(uri)?.use { backupRepository.importJsonV1(it, merge) }
    }

    suspend fun exportCsv(profileId: Long, uri: Uri, context: android.content.Context) {
        context.contentResolver.openOutputStream(uri)?.use { backupRepository.exportCsvForProfile(profileId, it) }
    }

    suspend fun exportEncrypted(uri: Uri, context: android.content.Context, passphrase: CharArray) {
        context.contentResolver.openOutputStream(uri)?.use {
            backupRepository.exportEncryptedJsonV1(it, passphrase)
        }
    }

    suspend fun importEncrypted(uri: Uri, context: android.content.Context, passphrase: CharArray, merge: Boolean) {
        context.contentResolver.openInputStream(uri)?.use {
            backupRepository.importEncryptedJsonV1(it, passphrase, merge)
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
    fun deleteActiveProfile() = viewModelScope.launch { dataWipeRepository.deleteActiveProfile() }
    fun deleteAllData() = viewModelScope.launch { dataWipeRepository.deleteAllData() }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit, viewModel: MeSettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.setStepSyncEnabled(true)
    }
    MeScaffold(
        title = stringResource(R.string.me_appearance),
        subtitle = stringResource(R.string.me_appearance_body),
        onBack = onBack,
    ) {
        val prefs by viewModel.prefs.collectAsStateWithLifecycle()
        PalettePicker(prefs.palette, viewModel::setPalette)
        ThemeModePicker(prefs.themeMode, viewModel::setThemeMode)
        LifeText(stringResource(R.string.sync_automatic), LifePlusType.section, modifier = Modifier.padding(top = 12.dp))
        CompactChip(
            label = stringResource(R.string.sync_steps),
            filled = prefs.stepSyncEnabled,
            onClick = {
                if (prefs.stepSyncEnabled) {
                    viewModel.setStepSyncEnabled(false)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                } else {
                    viewModel.setStepSyncEnabled(true)
                }
            },
            modifier = Modifier.padding(top = 8.dp),
        )
        LifeText(
            if (viewModel.stepSyncAvailable()) stringResource(R.string.sync_steps_available)
            else stringResource(R.string.sync_steps_unavailable),
            LifePlusType.caption,
            muted = true,
        )
        CompactChip(
            label = stringResource(R.string.sync_usage),
            filled = prefs.usageStatsSyncEnabled,
            onClick = { viewModel.setUsageSyncEnabled(!prefs.usageStatsSyncEnabled) },
            modifier = Modifier.padding(top = 8.dp),
        )
        LifeText(
            if (viewModel.usageAccessGranted()) stringResource(R.string.sync_usage_available)
            else stringResource(R.string.sync_usage_unavailable),
            LifePlusType.caption,
            muted = true,
        )
        if (!viewModel.usageAccessGranted()) {
            CompactChip(
                label = stringResource(R.string.sync_usage_open_settings),
                filled = true,
                onClick = { context.startActivity(viewModel.usageAccessSettingsIntent()) },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
fun SecurityScreen(onBack: () -> Unit, viewModel: MeSettingsViewModel = hiltViewModel()) {
    MeScaffold(
        title = stringResource(R.string.me_privacy),
        subtitle = stringResource(R.string.me_privacy_body),
        onBack = onBack,
    ) {
        val prefs by viewModel.prefs.collectAsStateWithLifecycle()
        var pinDraft by rememberSaveable { mutableStateOf("") }
        LifeText(stringResource(R.string.security_pin_body), LifePlusType.body, muted = true)
        BasicTextField(
            value = pinDraft,
            onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) pinDraft = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            textStyle = LifePlusType.body.copy(color = LocalLifePlusColors.current.ink),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            CompactChip(
                label = stringResource(R.string.security_set_pin),
                filled = true,
                onClick = {
                    if (pinDraft.length == 6) {
                        viewModel.setPin(pinDraft)
                        pinDraft = ""
                    }
                },
            )
            CompactChip(
                label = stringResource(R.string.security_clear_pin),
                filled = false,
                onClick = { viewModel.clearPin() },
            )
        }
        LifeText(stringResource(R.string.security_lock_method), LifePlusType.section, modifier = Modifier.padding(top = 12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactChip(
                label = stringResource(R.string.lock_mode_pin),
                filled = prefs.lockCredentialKind == LockCredentialKind.PIN,
                onClick = { viewModel.setLockCredentialKind(LockCredentialKind.PIN) },
            )
            CompactChip(
                label = stringResource(R.string.lock_mode_pattern),
                filled = prefs.lockCredentialKind == LockCredentialKind.PATTERN,
                onClick = { viewModel.setLockCredentialKind(LockCredentialKind.PATTERN) },
            )
        }
        var patternSetupStep by rememberSaveable { mutableStateOf(0) }
        var patternFirst by rememberSaveable { mutableStateOf<List<Int>?>(null) }
        var patternReset by rememberSaveable { mutableStateOf(0) }
        LifeText(stringResource(R.string.security_pattern_body), LifePlusType.body, muted = true, modifier = Modifier.padding(top = 8.dp))
        PatternLockPad(
            minPoints = 4,
            resetToken = patternReset,
            onPatternComplete = { dots ->
                when (patternSetupStep) {
                    0 -> {
                        patternFirst = dots
                        patternSetupStep = 1
                        patternReset++
                    }
                    else -> {
                        if (patternFirst == dots) {
                            viewModel.setPattern(dots)
                            patternSetupStep = 0
                            patternFirst = null
                        } else {
                            patternSetupStep = 0
                            patternFirst = null
                            patternReset++
                        }
                    }
                }
            },
        )
        LifeText(
            if (patternSetupStep == 0) stringResource(R.string.security_pattern_draw)
            else stringResource(R.string.security_pattern_confirm),
            LifePlusType.caption,
            muted = true,
        )
        CompactChip(
            label = stringResource(R.string.security_clear_pattern),
            filled = false,
            onClick = { viewModel.clearPattern() },
            modifier = Modifier.padding(top = 8.dp),
        )
        LifeText(stringResource(R.string.security_widget_unlock), LifePlusType.section, modifier = Modifier.padding(top = 12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 5, 10).forEach { min ->
                CompactChip(
                    label = "${min}m",
                    filled = prefs.widgetUnlockDurationMinutes == min,
                    onClick = { viewModel.setWidgetUnlockDurationMinutes(min) },
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clickable { viewModel.setFlagSecure(!prefs.flagSecure) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LifeText(stringResource(R.string.security_flag_secure), LifePlusType.section, modifier = Modifier.weight(1f))
            LifeText(
                if (prefs.flagSecure) stringResource(R.string.habit_on_today) else stringResource(R.string.habit_off_today),
                LifePlusType.caption,
            )
        }
        LifeText(stringResource(R.string.security_auto_lock), LifePlusType.section, modifier = Modifier.padding(top = 12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 1, 5, 15).forEach { min ->
                CompactChip(
                    label = if (min == 0) stringResource(R.string.auto_lock_off) else "${min}m",
                    filled = prefs.autoLockTimeoutMinutes == min,
                    onClick = { viewModel.setAutoLockTimeout(min) },
                )
            }
        }
        var confirmDeleteProfile by rememberSaveable { mutableStateOf(false) }
        var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
        CompactChip(
            label = stringResource(R.string.delete_active_profile),
            filled = false,
            onClick = { confirmDeleteProfile = true },
            modifier = Modifier.padding(top = 12.dp),
        )
        if (confirmDeleteProfile) {
            CompactChip(label = stringResource(R.string.confirm_delete), filled = true, onClick = {
                viewModel.deleteActiveProfile()
                confirmDeleteProfile = false
            })
        }
        CompactChip(
            label = stringResource(R.string.delete_all_data),
            filled = false,
            onClick = { confirmDeleteAll = true },
            modifier = Modifier.padding(top = 8.dp),
        )
        if (confirmDeleteAll) {
            CompactChip(label = stringResource(R.string.confirm_delete), filled = true, onClick = {
                viewModel.deleteAllData()
                confirmDeleteAll = false
            })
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
    var label by rememberSaveable { mutableStateOf("") }
    var weekdayMask by rememberSaveable { mutableStateOf(127) }
    var newHour by rememberSaveable { mutableStateOf(9) }
    var newMinute by rememberSaveable { mutableStateOf(0) }
    var selectedItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    MeScaffold(
        title = stringResource(R.string.me_reminders),
        subtitle = stringResource(R.string.me_reminders_body),
        onBack = onBack,
    ) {
        CompactChip(
            label = stringResource(R.string.reminder_quiet_hours),
            filled = prefs.quietHoursEnabled,
            onClick = { viewModel.setQuietHours(!prefs.quietHoursEnabled, prefs.quietHoursStartMinute, prefs.quietHoursEndMinute) },
        )
        CompactChip(
            label = stringResource(R.string.reminder_skip_goal_met),
            filled = prefs.skipReminderWhenGoalMet,
            onClick = { viewModel.setSkipReminderWhenGoalMet(!prefs.skipReminderWhenGoalMet) },
            modifier = Modifier.padding(top = 8.dp),
        )
        WeekdayMaskEditor(weekdayMask) { weekdayMask = it }
        reminders.forEach { reminder ->
            ReminderRowEditor(
                reminder = reminder,
                items = items,
                onUpdate = { viewModel.updateReminder(it) },
                onDelete = { viewModel.deleteReminder(profileId, reminder.id) },
                onWeekdays = { mask -> viewModel.updateReminderWeekdays(reminder, mask) },
            )
        }
        LifeText(stringResource(R.string.reminder_new), LifePlusType.section, modifier = Modifier.padding(top = 8.dp))
        BasicTextField(
            value = label,
            onValueChange = { label = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            textStyle = LifePlusType.body.copy(color = LocalLifePlusColors.current.ink),
        )
        LifeText(stringResource(R.string.reminder_linked_item), LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                CompactChip(
                    label = item.title,
                    filled = selectedItemId == item.id,
                    onClick = { selectedItemId = item.id },
                )
            }
        }
        ReminderTimeEditor(
            hour = newHour,
            minute = newMinute,
            onChange = { h, m ->
                newHour = h
                newMinute = m
            },
        )
        WeekdayMaskEditor(weekdayMask) { weekdayMask = it }
        CompactChip(
            label = stringResource(R.string.reminder_add),
            filled = true,
            onClick = {
                if (label.isNotBlank()) {
                    viewModel.addReminder(
                        profileId,
                        label.trim(),
                        selectedItemId ?: items.firstOrNull()?.id,
                        newHour,
                        newMinute,
                        weekdayMask,
                    )
                    label = ""
                }
            },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun BackupScreen(onBack: () -> Unit, viewModel: MeSettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    var showImportChoice by rememberSaveable { mutableStateOf(false) }
    var pendingImportUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var passphrase by rememberSaveable { mutableStateOf("") }
    var showUnencryptedWarning by rememberSaveable { mutableStateOf(false) }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { viewModel.exportJson(uri, context) }
    }
    val exportEncrypted = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && passphrase.isNotEmpty()) {
            scope.launch { viewModel.exportEncrypted(uri, context, passphrase.toCharArray()) }
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { viewModel.exportCsv(profileId, uri, context) }
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportChoice = true
        }
    }
    var showEncryptedImportChoice by rememberSaveable { mutableStateOf(false) }
    var pendingEncryptedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val importEncryptedPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingEncryptedUri = uri
            showEncryptedImportChoice = true
        }
    }
    if (showImportChoice && pendingImportUri != null) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            LifeText(stringResource(R.string.backup_import_mode), LifePlusType.section)
            CompactChip(
                label = stringResource(R.string.backup_merge),
                filled = true,
                onClick = {
                    scope.launch {
                        viewModel.importJson(pendingImportUri!!, context, merge = true)
                        showImportChoice = false
                    }
                },
                modifier = Modifier.padding(top = 8.dp),
            )
            CompactChip(
                label = stringResource(R.string.backup_replace),
                filled = false,
                onClick = {
                    scope.launch {
                        viewModel.importJson(pendingImportUri!!, context, merge = false)
                        showImportChoice = false
                    }
                },
                modifier = Modifier.padding(top = 8.dp),
            )
            CompactChip(
                label = stringResource(R.string.cancel),
                filled = false,
                onClick = { showImportChoice = false },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    if (showEncryptedImportChoice && pendingEncryptedUri != null) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            LifeText(stringResource(R.string.backup_import_encrypted_hint), LifePlusType.body, muted = true)
            LifeText(stringResource(R.string.backup_import_mode), LifePlusType.section, modifier = Modifier.padding(top = 8.dp))
            CompactChip(
                label = stringResource(R.string.backup_merge),
                filled = true,
                onClick = {
                    if (passphrase.isNotEmpty()) {
                        scope.launch {
                            viewModel.importEncrypted(
                                pendingEncryptedUri!!,
                                context,
                                passphrase.toCharArray(),
                                merge = true,
                            )
                            showEncryptedImportChoice = false
                        }
                    }
                },
                modifier = Modifier.padding(top = 8.dp),
            )
            CompactChip(
                label = stringResource(R.string.backup_replace),
                filled = false,
                onClick = {
                    if (passphrase.isNotEmpty()) {
                        scope.launch {
                            viewModel.importEncrypted(
                                pendingEncryptedUri!!,
                                context,
                                passphrase.toCharArray(),
                                merge = false,
                            )
                            showEncryptedImportChoice = false
                        }
                    }
                },
                modifier = Modifier.padding(top = 8.dp),
            )
            CompactChip(
                label = stringResource(R.string.cancel),
                filled = false,
                onClick = { showEncryptedImportChoice = false },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    if (showUnencryptedWarning) {
        LifeText(stringResource(R.string.backup_unencrypted_warning), LifePlusType.body, muted = true)
        CompactChip(
            label = stringResource(R.string.backup_export_anyway),
            filled = true,
            onClick = {
                showUnencryptedWarning = false
                exportJson.launch("lifeplus-backup.json")
            },
        )
    }
    MeScaffold(
        title = stringResource(R.string.backup_title),
        subtitle = stringResource(R.string.backup_body),
        onBack = onBack,
    ) {
        LifeText(stringResource(R.string.backup_passphrase_label), LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 8.dp))
        BasicTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textStyle = LifePlusType.body.copy(color = LocalLifePlusColors.current.ink),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            CompactChip(
                label = stringResource(R.string.backup_export_json),
                filled = true,
                onClick = { showUnencryptedWarning = true },
            )
            CompactChip(
                label = stringResource(R.string.backup_export_encrypted),
                filled = false,
                onClick = { exportEncrypted.launch("lifeplus-backup.lpbk") },
            )
            CompactChip(
                label = stringResource(R.string.backup_export_csv),
                filled = false,
                onClick = { exportCsv.launch("lifeplus-records.csv") },
            )
            CompactChip(
                label = stringResource(R.string.backup_import_json),
                filled = false,
                onClick = { importJson.launch(arrayOf("application/json")) },
            )
            CompactChip(
                label = stringResource(R.string.backup_import_encrypted),
                filled = false,
                onClick = { importEncryptedPicker.launch(arrayOf("application/octet-stream", "*/*")) },
            )
        }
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
private fun PalettePicker(selected: LifePalette, onSelect: (LifePalette) -> Unit) {
    val labels = mapOf(
        LifePalette.SUNSET to R.string.palette_sunset,
        LifePalette.TWILIGHT to R.string.palette_twilight,
        LifePalette.FOREST to R.string.palette_forest,
        LifePalette.OCEAN to R.string.palette_ocean,
        LifePalette.AURORA to R.string.palette_aurora,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LifePalette.entries.forEach { palette ->
            CompactChip(
                label = stringResource(labels[palette] ?: R.string.palette_sunset),
                filled = palette == selected,
                onClick = { onSelect(palette) },
            )
        }
    }
}

@Composable
fun WidgetDesignerMeScreen(onBack: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(bottom = DashboardBarClearance),
    ) {
        WidgetDesignerScreen(onBack = onBack)
    }
}

@Composable
private fun ReminderTimeEditor(hour: Int, minute: Int, onChange: (Int, Int) -> Unit) {
    LifeText(stringResource(R.string.reminder_time_label), LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        CompactChip(label = "−", filled = false, onClick = { onChange((hour + 23) % 24, minute) })
        LifeText(stringResource(R.string.reminder_time_format, hour, minute), LifePlusType.section)
        CompactChip(label = "+", filled = false, onClick = { onChange((hour + 1) % 24, minute) })
        CompactChip(label = stringResource(R.string.reminder_minute_down), filled = false, onClick = { onChange(hour, (minute + 59) % 60) })
        CompactChip(label = stringResource(R.string.reminder_minute_up), filled = false, onClick = { onChange(hour, (minute + 1) % 60) })
    }
}

@Composable
private fun ReminderRowEditor(
    reminder: ReminderEntity,
    items: List<com.health.lifeplus.data.local.TrackingItemEntity>,
    onUpdate: (ReminderEntity) -> Unit,
    onDelete: () -> Unit,
    onWeekdays: (Int) -> Unit,
) {
    var hour by rememberSaveable(reminder.id) { mutableStateOf(reminder.hour) }
    var minute by rememberSaveable(reminder.id) { mutableStateOf(reminder.minute) }
    var itemId by rememberSaveable(reminder.id) { mutableStateOf(reminder.itemId) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            LifeText(reminder.label, LifePlusType.section)
            ReminderTimeEditor(hour, minute) { h, m ->
                hour = h
                minute = m
                onUpdate(reminder.copy(hour = h, minute = m, itemId = itemId))
            }
            LifeText(stringResource(R.string.reminder_linked_item), LifePlusType.caption, muted = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { item ->
                    CompactChip(
                        label = item.title,
                        filled = itemId == item.id,
                        onClick = {
                            itemId = item.id
                            onUpdate(reminder.copy(hour = hour, minute = minute, itemId = item.id))
                        },
                    )
                }
            }
            WeekdayMaskEditor(reminder.weekdayMask, onWeekdays)
        }
        CompactChip(label = stringResource(R.string.delete), filled = false, onClick = onDelete)
    }
}

@Composable
private fun WeekdayMaskEditor(mask: Int, onChange: (Int) -> Unit) {
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        days.forEachIndexed { index, label ->
            val bit = 1 shl index
            val on = mask and bit != 0
            CompactChip(label = label, filled = on, onClick = {
                onChange(if (on) mask and bit.inv() else mask or bit)
            })
        }
    }
}

@Composable
private fun ThemeModePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { mode ->
            CompactChip(
                label = stringResource(
                    when (mode) {
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                        ThemeMode.SYSTEM -> R.string.theme_system
                    },
                ),
                filled = mode == selected,
                onClick = { onSelect(mode) },
            )
        }
    }
}