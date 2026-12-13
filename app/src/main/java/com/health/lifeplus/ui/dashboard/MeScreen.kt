package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.OnScreen
import com.health.lifeplus.ui.components.liquidGlass
import com.health.lifeplus.ui.components.popupCard
import com.health.lifeplus.ui.components.popupScrim
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.item.EditItemScreen
import com.health.lifeplus.ui.me.AppearanceScreen
import com.health.lifeplus.ui.me.BackupScreen
import com.health.lifeplus.ui.me.MeSettingsViewModel
import com.health.lifeplus.ui.me.RemindersScreen
import com.health.lifeplus.ui.me.SecurityScreen
import com.health.lifeplus.ui.me.WidgetDesignerMeScreen
import com.health.lifeplus.ui.onboarding.OnboardingViewModel
import com.health.lifeplus.ui.onboarding.ProfileBloodStep
import com.health.lifeplus.ui.onboarding.ProfileBirthdayStep
import com.health.lifeplus.ui.onboarding.LocalProfileFormOnDark
import com.health.lifeplus.ui.onboarding.ProfileFormField
import com.health.lifeplus.ui.onboarding.ProfileFormSun
import com.health.lifeplus.ui.onboarding.ProfileGenderStep
import com.health.lifeplus.ui.onboarding.ProfileMeasureStep
import com.health.lifeplus.ui.onboarding.ProfileNameStep
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
import java.time.LocalDate
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.health.lifeplus.domain.ProfileAvatars
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal enum class SettingsDestination {
    Hub,
    Habits,
    Appearance,
    Reminders,
    Backup,
    Security,
    WidgetDesigner,
    Profiles,
    EditItem,
}

private enum class ProfileField {
    Name,
    Gender,
    Birth,
    Height,
    Weight,
    Blood,
}

@Composable
fun MeScreen(
    onOpenSettings: () -> Unit,
    viewModel: MeSettingsViewModel = hiltViewModel(),
) {
    var switchBanner by remember { mutableStateOf<String?>(null) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var editField by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.prunePlaceholders()
    }

    LaunchedEffect(switchBanner) {
        if (switchBanner != null) {
            delay(2_200)
            switchBanner = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        MeProfileRoot(
            viewModel = viewModel,
            onOpenSettings = onOpenSettings,
            onChangeProfile = { pickerOpen = true },
            onEditField = { editField = it.name },
        )

        ProfileSwitchSuccessBanner(
            message = switchBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 10.dp),
        )

        if (pickerOpen) {
            ProfileSwitcherDialog(
                viewModel = viewModel,
                onDismiss = { pickerOpen = false },
                onSwitched = { message ->
                    pickerOpen = false
                    switchBanner = message
                },
            )
        }

        val field = editField?.let { runCatching { ProfileField.valueOf(it) }.getOrNull() }
        val activeId by viewModel.activeProfileId.collectAsStateWithLifecycle()
        if (field != null && activeId > 0) {
            ProfileFieldEditDialog(
                profileId = activeId,
                field = field,
                viewModel = viewModel,
                onDismiss = { editField = null },
                onSaved = { message ->
                    editField = null
                    switchBanner = message
                },
            )
        }
    }
}

/** Compose Navigation routes for the Settings hub and its pages. */
object SettingsRoutes {
    const val HUB = "settings"
    const val PREFIX = "settings/"

    /** True for the Settings hub and every page under it. */
    fun isSettings(route: String?): Boolean = route != null && (route == HUB || route.startsWith(PREFIX))
    private const val ARG_ITEM = "itemId"
    private const val ARG_CATEGORY = "category"
    internal const val EDIT_ITEM = "settings/edit_item?$ARG_ITEM={$ARG_ITEM}&$ARG_CATEGORY={$ARG_CATEGORY}"

    internal fun page(dest: SettingsDestination): String =
        if (dest == SettingsDestination.Hub) HUB else PREFIX + dest.name.lowercase()

    internal fun editItem(itemId: Long, category: String): String =
        "settings/edit_item?$ARG_ITEM=$itemId&$ARG_CATEGORY=${android.net.Uri.encode(category)}"

    internal val editItemArguments = listOf(
        navArgument(ARG_ITEM) {
            type = NavType.LongType
            defaultValue = 0L
        },
        navArgument(ARG_CATEGORY) {
            type = NavType.StringType
            defaultValue = ""
        },
    )

    internal fun itemId(entry: NavBackStackEntry): Long = entry.arguments?.getLong(ARG_ITEM) ?: 0L

    internal fun category(entry: NavBackStackEntry): String = entry.arguments?.getString(ARG_CATEGORY).orEmpty()
}

/**
 * Settings hub and every settings page as Compose Navigation destinations, so the phone's
 * Back button returns to the previous page instead of closing the app.
 */
fun NavGraphBuilder.settingsDestinations(navController: NavHostController) {
    fun page(dest: SettingsDestination, content: @Composable (back: () -> Unit) -> Unit) {
        composable(SettingsRoutes.page(dest)) {
            // Ignore a second tap while the page is already leaving.
            val back = dropUnlessResumed { navController.popBackStack() }
            content(back)
        }
    }
    page(SettingsDestination.Hub) {
        MeSettingsHub(onNavigate = { navController.navigate(SettingsRoutes.page(it)) { launchSingleTop = true } })
    }
    page(SettingsDestination.Habits) { back ->
        HabitsScreen(
            onEditItem = { id -> navController.navigate(SettingsRoutes.editItem(id, "")) },
            onAddHabit = { category -> navController.navigate(SettingsRoutes.editItem(0L, category)) },
            onBack = back,
        )
    }
    page(SettingsDestination.Profiles) { back -> ManageProfilesPage(onBack = back, viewModel = hiltViewModel()) }
    page(SettingsDestination.Appearance) { back -> AppearanceScreen(onBack = back) }
    page(SettingsDestination.Reminders) { back -> RemindersScreen(onBack = back) }
    page(SettingsDestination.WidgetDesigner) { back -> WidgetDesignerMeScreen(onBack = back) }
    page(SettingsDestination.Backup) { back -> BackupScreen(onBack = back) }
    page(SettingsDestination.Security) { back -> SecurityScreen(onBack = back) }
    composable(SettingsRoutes.EDIT_ITEM, arguments = SettingsRoutes.editItemArguments) { entry ->
        val itemId = SettingsRoutes.itemId(entry)
        val category = SettingsRoutes.category(entry)
        EditItemScreen(
            itemId = itemId,
            draftCategory = category.takeIf { itemId <= 0L && it.isNotEmpty() },
            onBack = dropUnlessResumed { navController.popBackStack() },
        )
    }
}

@Composable
private fun MeProfileRoot(
    viewModel: MeSettingsViewModel,
    onOpenSettings: () -> Unit,
    onChangeProfile: () -> Unit,
    onEditField: (ProfileField) -> Unit,
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val active = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
    val missing = stringResource(R.string.me_profile_missing)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifePlusPageHeader(
                title = stringResource(R.string.me_active_profile),
                subtitle = stringResource(R.string.me_active_subtitle),
                onOpenSettings = onOpenSettings,
            )
            if (active == null) {
                Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                    LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
                }
            } else {
                ActiveProfileCard(
                    profile = active,
                    missing = missing,
                    onEditField = onEditField,
                    onAvatarUri = { viewModel.setProfileAvatarFromUri(active.id, it) },
                    onAvatarPath = { viewModel.setProfileAvatarFromPath(active.id, it) },
                    onAvatarClear = { viewModel.clearProfileAvatar(active.id) },
                )
            }
            CompactChip(
                label = stringResource(R.string.me_change_profile),
                filled = true,
                onClick = onChangeProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ActiveProfileCard(
    profile: ProfileEntity,
    missing: String,
    onEditField: (ProfileField) -> Unit,
    onAvatarUri: (android.net.Uri) -> Unit,
    onAvatarPath: (String) -> Unit,
    onAvatarClear: () -> Unit,
) {
    var editing by rememberSaveable(profile.id) { mutableStateOf(false) }
    val edit: (ProfileField) -> (() -> Unit)? = { field -> if (editing) ({ onEditField(field) }) else null }
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp)
            .riseIn(0),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatarEditor(
                avatarKey = profile.avatarKey,
                diameter = 56.dp,
                onPickUri = onAvatarUri,
                onPickPath = onAvatarPath,
                onClear = onAvatarClear,
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                LifeText(profile.name, LifePlusType.section, maxLines = 1)
                LifeText(stringResource(R.string.profile_active), LifePlusType.caption, muted = true)
            }
            EditToggle(editing = editing, onToggle = { editing = !editing })
        }
        // The name only gets its own row while editing, so the header stays clean.
        androidx.compose.animation.AnimatedVisibility(
            visible = editing,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(),
        ) {
            ProfileInfoRow(
                stringResource(R.string.profile_edit_name),
                profile.name,
                onClick = edit(ProfileField.Name),
            )
        }
        ProfileInfoRow(
            stringResource(R.string.profile_edit_gender),
            genderLabel(profile.gender) ?: missing,
            onClick = edit(ProfileField.Gender),
        )
        ProfileInfoRow(
            stringResource(R.string.profile_edit_birth),
            profile.birthDate ?: missing,
            onClick = edit(ProfileField.Birth),
        )
        ProfileInfoRow(
            stringResource(R.string.profile_edit_height),
            profile.heightCm?.let { "${formatNumber(it)} ${stringResource(R.string.profile_create_cm)}" } ?: missing,
            onClick = edit(ProfileField.Height),
        )
        ProfileInfoRow(
            stringResource(R.string.profile_edit_weight),
            profile.weightKg?.let { "${formatNumber(it)} ${stringResource(R.string.profile_create_kg)}" } ?: missing,
            onClick = edit(ProfileField.Weight),
        )
        ProfileInfoRow(
            stringResource(R.string.profile_edit_blood),
            profile.bloodGroup ?: missing,
            onClick = edit(ProfileField.Blood),
        )
    }
}

@Composable
private fun ProfileAvatarImage(
    avatarKey: String?,
    diameter: Dp,
) {
    val context = LocalContext.current
    val painter = remember(avatarKey) {
        ProfileAvatars.decode(context, avatarKey)?.asImageBitmap()?.let { BitmapPainter(it) }
    }
    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(diameter)
                .clip(CircleShape),
        )
    } else {
        HabitOrb(
            iconKey = "person",
            tint = LocalLifePlusColors.current.sun,
            diameter = diameter,
        )
    }
}

@Composable
private fun ProfileAvatarEditor(
    avatarKey: String?,
    diameter: Dp,
    onPickUri: (android.net.Uri) -> Unit,
    onPickPath: (String) -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var capturePath by rememberSaveable { mutableStateOf<String?>(null) }

    val pickGallery = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) onPickUri(uri)
        showPicker = false
    }
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { ok ->
        val path = capturePath
        capturePath = null
        if (ok && !path.isNullOrBlank()) onPickPath(path)
        showPicker = false
    }
    val requestCamera = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                com.health.lifeplus.data.text.AppText.string(context, R.string.profile_avatar_camera_denied),
                Toast.LENGTH_SHORT,
            ).show()
            return@rememberLauncherForActivityResult
        }
        val file = ProfileAvatars.createCaptureFile(context)
        capturePath = file.absolutePath
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.habit_icon_files",
            file,
        )
        takePicture.launch(uri)
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val file = ProfileAvatars.createCaptureFile(context)
            capturePath = file.absolutePath
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.habit_icon_files",
                file,
            )
            takePicture.launch(uri)
        } else {
            requestCamera.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        Modifier
            .size(diameter)
            .clip(CircleShape)
            .clickable { showPicker = true },
        contentAlignment = Alignment.Center,
    ) {
        ProfileAvatarImage(avatarKey = avatarKey, diameter = diameter)
    }

    if (showPicker) {
        val colors = LocalLifePlusColors.current
        Dialog(
            onDismissRequest = { showPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(0.9f)
                    .liquidGlass(RoundedCornerShape(22.dp), strong = true)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileAvatarImage(avatarKey = avatarKey, diameter = 72.dp)
                LifeText(stringResource(R.string.profile_avatar_change), LifePlusType.section)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactChip(
                        label = stringResource(R.string.profile_avatar_upload),
                        filled = false,
                        onClick = { pickGallery.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                    CompactChip(
                        label = stringResource(R.string.profile_avatar_camera),
                        filled = false,
                        onClick = { launchCamera() },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }
                if (ProfileAvatars.isCustom(avatarKey)) {
                    CompactChip(
                        label = stringResource(R.string.profile_avatar_remove),
                        filled = false,
                        onClick = {
                            onClear()
                            showPicker = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true,
                    )
                }
                CompactChip(
                    label = stringResource(R.string.cancel),
                    filled = true,
                    onClick = { showPicker = false },
                    modifier = Modifier.fillMaxWidth(),
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    emphasize: Boolean = false,
) {
    // The row itself is not tappable; editing goes through its own Edit button.
    val colors = LocalLifePlusColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emphasize) {
            LifeText(value, LifePlusType.section, modifier = Modifier.weight(1f))
        } else {
            LifeText(label, LifePlusType.caption, muted = true, modifier = Modifier.weight(1f))
            LifeText(value, LifePlusType.body)
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = onClick != null,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.6f),
        ) {
            Box(
                Modifier
                    .padding(start = 10.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.ink.copy(alpha = 0.08f))
                    .clickable { onClick?.invoke() }
                    .then(Modifier),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_edit_pencil),
                    contentDescription = null,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(colors.ink.copy(alpha = 0.75f)),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/** Small pill in the profile card header: "Edit" (pencil) ↔ "Done" (check). */
@Composable
private fun EditToggle(editing: Boolean, onToggle: () -> Unit) {
    val colors = LocalLifePlusColors.current
    val background by androidx.compose.animation.animateColorAsState(
        if (editing) colors.positive else colors.ink.copy(alpha = 0.08f),
        label = "editToggle",
    )
    val content = if (editing) Color.White else colors.ink
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(if (editing) R.drawable.ic_check else R.drawable.ic_edit_pencil),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(content),
            modifier = Modifier.size(14.dp),
        )
        LifeText(
            stringResource(if (editing) R.string.profile_edit_done else R.string.profile_edit_button),
            LifePlusType.caption,
            color = content,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}

private fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

@Composable
private fun MeSettingsHub(
    onNavigate: (SettingsDestination) -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsPageHeader(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_intro),
                showLogo = true,
            )
            MeRow(
                icon = "person",
                title = stringResource(R.string.manage_profiles),
                body = stringResource(R.string.manage_profiles_body),
                index = 0,
                onClick = { onNavigate(SettingsDestination.Profiles) },
            )
            MeRow(
                icon = "spark",
                title = stringResource(R.string.add_habits),
                body = stringResource(R.string.habits_manage_body),
                index = 1,
                onClick = { onNavigate(SettingsDestination.Habits) },
            )
            MeRow(
                icon = "settings",
                title = stringResource(R.string.me_appearance),
                body = stringResource(R.string.me_appearance_body),
                index = 2,
                onClick = { onNavigate(SettingsDestination.Appearance) },
            )
            MeRow(
                icon = "clock",
                title = stringResource(R.string.me_reminders),
                body = stringResource(R.string.me_reminders_body),
                index = 3,
                onClick = { onNavigate(SettingsDestination.Reminders) },
            )
            MeRow(
                icon = "leaf",
                title = stringResource(R.string.me_widgets),
                body = stringResource(R.string.me_widgets_body),
                index = 4,
                onClick = { onNavigate(SettingsDestination.WidgetDesigner) },
            )
            MeRow(
                icon = "check",
                title = stringResource(R.string.me_privacy),
                body = stringResource(R.string.me_privacy_body),
                index = 5,
                onClick = { onNavigate(SettingsDestination.Security) },
            )
            MeRow(
                icon = "settings",
                title = stringResource(R.string.backup_title),
                body = stringResource(R.string.backup_body),
                index = 6,
                onClick = { onNavigate(SettingsDestination.Backup) },
            )
            OnScreen(placeholderHeight = 120.dp) { Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp).riseIn(7)) {
                LifeText(stringResource(R.string.me_privacy_notice_title), LifePlusType.section)
                LifeText(
                    stringResource(R.string.me_privacy_notice_body),
                    LifePlusType.body,
                    muted = true,
                    modifier = Modifier.padding(top = 6.dp),
                )
            } }
        }
    }
}

@Composable
private fun ProfileSwitcherDialog(
    viewModel: MeSettingsViewModel,
    onDismiss: () -> Unit,
    onSwitched: (displayName: String) -> Unit,
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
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
        )
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(bottom = 24.dp)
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
            LifeText(stringResource(R.string.me_switch_profile_title), LifePlusType.section)
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                profiles.forEach { profile ->
                    val selected = profile.id == activeId
                    val switchedMessage = stringResource(R.string.me_profile_switched, profile.name)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) colors.sun.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.55f),
                            )
                            .border(
                                width = if (selected) 1.5.dp else 0.dp,
                                color = if (selected) colors.sun else Color.Transparent,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                if (selected) {
                                    onDismiss()
                                } else {
                                    viewModel.switchProfile(profile.id) {
                                        onSwitched(switchedMessage)
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileAvatarImage(avatarKey = profile.avatarKey, diameter = 36.dp)
                        LifeText(
                            profile.name,
                            LifePlusType.section,
                            modifier = Modifier.padding(start = 10.dp).weight(1f),
                        )
                        if (selected) {
                            LifeText(
                                stringResource(R.string.profile_active),
                                LifePlusType.caption,
                                color = colors.sun,
                            )
                        }
                    }
                }
            }
            CompactChip(
                label = stringResource(R.string.close),
                filled = false,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProfileFieldEditDialog(
    profileId: Long,
    field: ProfileField,
    viewModel: MeSettingsViewModel,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val profile = profiles.firstOrNull { it.id == profileId } ?: return

    var name by rememberSaveable(profile.id, field) { mutableStateOf(profile.name) }
    var gender by rememberSaveable(profile.id, field) { mutableStateOf(profile.gender) }
    var birthYear by rememberSaveable(profile.id, field) {
        mutableStateOf(profile.birthDate?.let { runCatching { LocalDate.parse(it).year }.getOrNull() } ?: 2000)
    }
    var birthMonth by rememberSaveable(profile.id, field) {
        mutableStateOf(profile.birthDate?.let { runCatching { LocalDate.parse(it).monthValue }.getOrNull() } ?: 1)
    }
    var birthDay by rememberSaveable(profile.id, field) {
        mutableStateOf(profile.birthDate?.let { runCatching { LocalDate.parse(it).dayOfMonth }.getOrNull() } ?: 1)
    }
    var heightCm by rememberSaveable(profile.id, field) {
        mutableStateOf(profile.heightCm?.toInt() ?: 170)
    }
    var weightKg by rememberSaveable(profile.id, field) {
        mutableStateOf(profile.weightKg?.toInt() ?: 60)
    }
    var blood by rememberSaveable(profile.id, field) { mutableStateOf(profile.bloodGroup) }

    val canSave = when (field) {
        ProfileField.Name -> name.isNotBlank()
        ProfileField.Gender -> !gender.isNullOrBlank()
        ProfileField.Birth -> true
        ProfileField.Height -> true
        ProfileField.Weight -> true
        ProfileField.Blood -> !blood.isNullOrBlank()
    }

    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
        )
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(bottom = 24.dp)
                .popupCard(RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(if (dark) Color(0xFF1C1830) else ProfileFormField.copy(alpha = 0.98f))
                .border(
                    1.dp,
                    if (dark) colors.glassBorder else ProfileFormSun.copy(alpha = 0.4f),
                    RoundedCornerShape(28.dp),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CompositionLocalProvider(LocalProfileFormOnDark provides dark) {
                when (field) {
                    ProfileField.Name -> ProfileNameStep(name) { name = it.take(40) }
                    ProfileField.Gender -> ProfileGenderStep(gender) { gender = it }
                    ProfileField.Birth -> ProfileBirthdayStep(
                        year = birthYear,
                        month = birthMonth,
                        day = birthDay,
                        onYear = { birthYear = it },
                        onMonth = { birthMonth = it },
                        onDay = { birthDay = it },
                    )
                    ProfileField.Height -> ProfileMeasureStep(
                        title = stringResource(R.string.profile_create_height_title),
                        unit = stringResource(R.string.profile_create_cm),
                        values = (OnboardingViewModel.HEIGHT_MIN..OnboardingViewModel.HEIGHT_MAX).toList(),
                        selected = heightCm,
                        onSelected = { heightCm = it },
                    )
                    ProfileField.Weight -> ProfileMeasureStep(
                        title = stringResource(R.string.profile_create_weight_title),
                        unit = stringResource(R.string.profile_create_kg),
                        values = (OnboardingViewModel.WEIGHT_MIN..OnboardingViewModel.WEIGHT_MAX).toList(),
                        selected = weightKg,
                        onSelected = { weightKg = it },
                    )
                    ProfileField.Blood -> ProfileBloodStep(blood) { blood = it }
                }
                }
            }
            val fieldLabel = when (field) {
                ProfileField.Name -> stringResource(R.string.profile_edit_name)
                ProfileField.Gender -> stringResource(R.string.profile_edit_gender)
                ProfileField.Birth -> stringResource(R.string.profile_edit_birth)
                ProfileField.Height -> stringResource(R.string.profile_edit_height)
                ProfileField.Weight -> stringResource(R.string.profile_edit_weight)
                ProfileField.Blood -> stringResource(R.string.profile_edit_blood)
            }
            val savedMessage = stringResource(R.string.me_profile_updated, fieldLabel)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompactChip(
                    label = stringResource(R.string.cancel),
                    filled = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                CompactChip(
                    label = stringResource(R.string.save),
                    filled = true,
                    onClick = {
                        if (!canSave) return@CompactChip
                        viewModel.updateProfile(profileId) { current ->
                            when (field) {
                                ProfileField.Name -> current.copy(name = name.trim())
                                ProfileField.Gender -> current.copy(gender = gender)
                                ProfileField.Birth -> current.copy(
                                    birthDate = runCatching {
                                        LocalDate.of(
                                            birthYear,
                                            birthMonth,
                                            birthDay.coerceAtMost(
                                                LocalDate.of(birthYear, birthMonth, 1).lengthOfMonth(),
                                            ),
                                        ).toString()
                                    }.getOrNull(),
                                )
                                ProfileField.Height -> current.copy(heightCm = heightCm.toDouble())
                                ProfileField.Weight -> current.copy(weightKg = weightKg.toDouble())
                                ProfileField.Blood -> current.copy(bloodGroup = blood)
                            }
                        }
                        onSaved(savedMessage)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProfileSwitchSuccessBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.positive.copy(alpha = 0.95f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            LifeText(
                message.orEmpty(),
                LifePlusType.caption,
                color = Color.White,
            )
        }
    }
}

/** Stored gender values are English keys ("male"); show the translated word. */
@Composable
private fun genderLabel(gender: String?): String? = when (gender?.lowercase()) {
    null, "" -> null
    "female" -> stringResource(R.string.profile_gender_female)
    "male" -> stringResource(R.string.profile_gender_male)
    "other" -> stringResource(R.string.profile_gender_other)
    else -> gender.replaceFirstChar { it.uppercase() }
}

@Composable
private fun MeRow(
    icon: String,
    title: String,
    body: String,
    index: Int,
    onClick: (() -> Unit)? = null,
) = OnScreen(placeholderHeight = 88.dp, eager = index < 5) {
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp)
            .riseIn(index),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandIcon(icon, Modifier.size(28.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            LifeText(title, LifePlusType.section)
            LifeText(body, LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun ManageProfilesPage(
    onBack: () -> Unit,
    viewModel: MeSettingsViewModel,
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editField by rememberSaveable { mutableStateOf<String?>(null) }
    var banner by remember { mutableStateOf<String?>(null) }
    val deleteTarget = profiles.firstOrNull { it.id == deleteId }
    val editTarget = profiles.firstOrNull { it.id == editId }
    val canDelete = profiles.size > 1
    val createdPattern = stringResource(R.string.me_profile_created)
    val deletedPattern = stringResource(R.string.me_profile_deleted)
    val missing = stringResource(R.string.me_profile_missing)

    LaunchedEffect(banner) {
        if (banner != null) {
            delay(2_200)
            banner = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsPageHeader(
                title = stringResource(R.string.manage_profiles),
                subtitle = stringResource(R.string.manage_profiles_body),
                onBack = onBack,
            )
            profiles.forEachIndexed { profileIndex, profile ->
                val switchedMessage = stringResource(R.string.me_profile_switched, profile.name)
                val selected = profile.id == activeId
                OnScreen(placeholderHeight = 64.dp, eager = profileIndex < 8) { Row(
                    Modifier
                        .fillMaxWidth()
                        .glassSurface(18.dp)
                        .clickable {
                            if (!selected) {
                                viewModel.switchProfile(profile.id) { banner = switchedMessage }
                            }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatarImage(avatarKey = profile.avatarKey, diameter = 36.dp)
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        LifeText(profile.name, LifePlusType.section)
                        if (selected) {
                            LifeText(stringResource(R.string.profile_active), LifePlusType.caption, color = colors.sun)
                        }
                    }
                    CompactChip(
                        label = stringResource(R.string.profile_edit),
                        filled = false,
                        onClick = {
                            editId = profile.id
                            editField = null
                        },
                    )
                    if (canDelete) {
                        CompactChip(
                            label = stringResource(R.string.profile_delete),
                            filled = false,
                            onClick = { deleteId = profile.id },
                        )
                    }
                } }
            }
            if (!canDelete) {
                LifeText(stringResource(R.string.profile_delete_last), LifePlusType.caption, muted = true)
            }
            CompactChip(
                label = stringResource(R.string.profile_new),
                filled = true,
                onClick = { creating = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ProfileSwitchSuccessBanner(
            message = banner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
        )
        if (creating) {
            CreateProfileDialog(
                onDismiss = { creating = false },
                onCreate = { name, gender, birth, height, weight, blood ->
                    viewModel.createDetailedProfile(name, gender, birth, height, weight, blood) {
                        banner = createdPattern.format(name)
                    }
                },
            )
        }
        deleteTarget?.let { target ->
            ConfirmDeleteProfileDialog(
                name = target.name,
                onDismiss = { deleteId = null },
                onConfirm = {
                    val removed = target.name
                    viewModel.deleteProfile(target.id) {
                        deleteId = null
                        banner = deletedPattern.format(removed)
                    }
                },
            )
        }
        editTarget?.let { target ->
            val field = editField?.let { runCatching { ProfileField.valueOf(it) }.getOrNull() }
            if (field != null) {
                ProfileFieldEditDialog(
                    profileId = target.id,
                    field = field,
                    viewModel = viewModel,
                    onDismiss = { editField = null },
                    onSaved = { message ->
                        editField = null
                        banner = message
                    },
                )
            } else {
                ManageProfileEditSheet(
                    profile = target,
                    missing = missing,
                    onDismiss = { editId = null },
                    onEditField = { editField = it.name },
                    onAvatarUri = { viewModel.setProfileAvatarFromUri(target.id, it) },
                    onAvatarPath = { viewModel.setProfileAvatarFromPath(target.id, it) },
                    onAvatarClear = { viewModel.clearProfileAvatar(target.id) },
                )
            }
        }
    }
}

@Composable
private fun ManageProfileEditSheet(
    profile: ProfileEntity,
    missing: String,
    onDismiss: () -> Unit,
    onEditField: (ProfileField) -> Unit,
    onAvatarUri: (android.net.Uri) -> Unit,
    onAvatarPath: (String) -> Unit,
    onAvatarClear: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(bottom = 24.dp)
                .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatarEditor(
                    avatarKey = profile.avatarKey,
                    diameter = 52.dp,
                    onPickUri = onAvatarUri,
                    onPickPath = onAvatarPath,
                    onClear = onAvatarClear,
                )
                Column(Modifier.padding(start = 12.dp)) {
                    LifeText(stringResource(R.string.profile_edit_title), LifePlusType.section)
                    LifeText(profile.name, LifePlusType.caption, muted = true)
                }
            }
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProfileInfoRow(
                    stringResource(R.string.profile_edit_name),
                    profile.name,
                    onClick = { onEditField(ProfileField.Name) },
                )
                ProfileInfoRow(
                    stringResource(R.string.profile_edit_gender),
                    genderLabel(profile.gender) ?: missing,
                    onClick = { onEditField(ProfileField.Gender) },
                )
                ProfileInfoRow(
                    stringResource(R.string.profile_edit_birth),
                    profile.birthDate ?: missing,
                    onClick = { onEditField(ProfileField.Birth) },
                )
                ProfileInfoRow(
                    stringResource(R.string.profile_edit_height),
                    profile.heightCm?.let { "${formatNumber(it)} ${stringResource(R.string.profile_create_cm)}" } ?: missing,
                    onClick = { onEditField(ProfileField.Height) },
                )
                ProfileInfoRow(
                    stringResource(R.string.profile_edit_weight),
                    profile.weightKg?.let { "${formatNumber(it)} ${stringResource(R.string.profile_create_kg)}" } ?: missing,
                    onClick = { onEditField(ProfileField.Weight) },
                )
                ProfileInfoRow(
                    stringResource(R.string.profile_edit_blood),
                    profile.bloodGroup ?: missing,
                    onClick = { onEditField(ProfileField.Blood) },
                )
            }
            CompactChip(
                label = stringResource(R.string.close),
                filled = false,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CreateProfileDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        gender: String?,
        birthDate: String?,
        heightCm: Double?,
        weightKg: Double?,
        bloodGroup: String?,
    ) -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf<String?>(null) }
    var birthYear by rememberSaveable { mutableStateOf(2000) }
    var birthMonth by rememberSaveable { mutableStateOf(1) }
    var birthDay by rememberSaveable { mutableStateOf(1) }
    var heightCm by rememberSaveable { mutableStateOf(170) }
    var weightKg by rememberSaveable { mutableStateOf(60) }
    var blood by rememberSaveable { mutableStateOf<String?>(null) }
    val canContinue = when (step) {
        0 -> name.isNotBlank()
        1 -> true
        2 -> !gender.isNullOrBlank()
        3 -> true
        4 -> true
        else -> !blood.isNullOrBlank()
    }
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
        )
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(bottom = 24.dp)
                .popupCard(RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(if (dark) Color(0xFF1C1830) else ProfileFormField.copy(alpha = 0.98f))
                .border(
                    1.dp,
                    if (dark) colors.glassBorder else ProfileFormSun.copy(alpha = 0.4f),
                    RoundedCornerShape(28.dp),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CompositionLocalProvider(LocalProfileFormOnDark provides dark) {
                when (step) {
                    0 -> ProfileNameStep(name) { name = it.take(40) }
                    1 -> ProfileBirthdayStep(birthYear, birthMonth, birthDay, { birthYear = it }, { birthMonth = it }, { birthDay = it })
                    2 -> ProfileGenderStep(gender) { gender = it }
                    3 -> ProfileMeasureStep(
                        title = stringResource(R.string.profile_create_height_title),
                        unit = stringResource(R.string.profile_create_cm),
                        values = (OnboardingViewModel.HEIGHT_MIN..OnboardingViewModel.HEIGHT_MAX).toList(),
                        selected = heightCm,
                        onSelected = { heightCm = it },
                    )
                    4 -> ProfileMeasureStep(
                        title = stringResource(R.string.profile_create_weight_title),
                        unit = stringResource(R.string.profile_create_kg),
                        values = (OnboardingViewModel.WEIGHT_MIN..OnboardingViewModel.WEIGHT_MAX).toList(),
                        selected = weightKg,
                        onSelected = { weightKg = it },
                    )
                    else -> ProfileBloodStep(blood) { blood = it }
                }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactChip(
                    label = stringResource(R.string.cancel),
                    filled = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                CompactChip(
                    label = stringResource(if (step < 5) R.string.profile_create_continue else R.string.profile_create),
                    filled = true,
                    onClick = {
                        if (!canContinue) return@CompactChip
                        if (step < 5) {
                            step += 1
                        } else {
                            val birth = runCatching {
                                LocalDate.of(
                                    birthYear,
                                    birthMonth,
                                    birthDay.coerceAtMost(LocalDate.of(birthYear, birthMonth, 1).lengthOfMonth()),
                                ).toString()
                            }.getOrNull()
                            onCreate(
                                name.trim(),
                                gender,
                                birth,
                                heightCm.toDouble(),
                                weightKg.toDouble(),
                                blood,
                            )
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ConfirmDeleteProfileDialog(
    name: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
        )
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(bottom = 24.dp)
                .popupCard(RoundedCornerShape(28.dp))
                .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(stringResource(R.string.profile_delete_title), LifePlusType.section)
            LifeText(stringResource(R.string.profile_delete_body, name), LifePlusType.body, muted = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactChip(
                    label = stringResource(R.string.cancel),
                    filled = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                CompactChip(
                    label = stringResource(R.string.profile_delete),
                    filled = true,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
