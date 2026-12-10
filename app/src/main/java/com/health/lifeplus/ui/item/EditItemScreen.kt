package com.health.lifeplus.ui.item

import com.health.lifeplus.ui.components.popupCard
import com.health.lifeplus.ui.components.popupScrim
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.domain.HabitIconOptions
import com.health.lifeplus.domain.HabitIcons
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.dashboard.CompactChip
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.SettingsPageHeader
import com.health.lifeplus.ui.onboarding.NumberWheelPicker
import com.health.lifeplus.ui.onboarding.ProfileFormField
import com.health.lifeplus.ui.onboarding.ProfileFormInk
import com.health.lifeplus.ui.onboarding.ProfileFormMuted
import com.health.lifeplus.ui.onboarding.ProfileFormSun
import com.health.lifeplus.ui.onboarding.ProfileFormTrack
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
import com.health.lifeplus.ui.theme.itemColor

@Composable
fun EditItemScreen(
    itemId: Long,
    draftCategory: String? = null,
    onBack: () -> Unit,
    viewModel: EditItemViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId, draftCategory) { viewModel.load(itemId, draftCategory) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    val goalValues = remember { (0..500).toList() }
    val stepValues = remember { (1..100).toList() }
    val goalSelected = state.goal.toDoubleOrNull()?.toInt()?.coerceIn(0, 500) ?: 0
    val stepSelected = state.step.toDoubleOrNull()?.toInt()?.coerceIn(1, 100) ?: 1
    val isCustom = state.builtInKey == null
    val canToggle = !isCustom || state.goal.toDoubleOrNull() != null
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp)
            .padding(bottom = DashboardBarClearance)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(
                if (state.isDraft) R.string.edit_item_new_title else R.string.edit_item_title,
            ),
            subtitle = stringResource(R.string.edit_item_body),
            onBack = onBack,
        )
        if (state.loading) {
            Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(22.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LifeText(
                        stringResource(R.string.edit_item_name),
                        LifePlusType.section,
                        modifier = Modifier.weight(1f),
                    )
                    HabitEnabledSwitch(
                        checked = state.enabled,
                        enabled = canToggle,
                        onCheckedChange = viewModel::setEnabled,
                    )
                }
                val dark = colors.isDarkUi()
                val fieldColor = if (dark) Color(0xFF2A2440) else ProfileFormField
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(fieldColor)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = state.title,
                        onValueChange = viewModel::setTitle,
                        singleLine = true,
                        textStyle = LifePlusType.body.copy(color = if (dark) colors.ink else ProfileFormInk),
                        cursorBrush = SolidColor(if (dark) colors.ink else ProfileFormInk),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!canToggle) {
                    LifeText(
                        stringResource(R.string.habit_needs_goal_hint),
                        LifePlusType.caption,
                        muted = true,
                    )
                }

                HabitNumberField(
                    label = stringResource(R.string.edit_item_goal),
                    text = state.goal,
                    onText = viewModel::setGoal,
                    values = goalValues,
                    selected = goalSelected,
                    onSelected = { viewModel.setGoal(it.toString()) },
                )

                HabitNumberField(
                    label = stringResource(R.string.edit_item_step),
                    text = state.step,
                    onText = viewModel::setStep,
                    values = stepValues,
                    selected = stepSelected,
                    onSelected = { viewModel.setStep(it.toString()) },
                )

                LifeText(stringResource(R.string.edit_item_icon), LifePlusType.section)
                HabitIconPicker(
                    iconKey = state.iconKey,
                    colorKey = state.colorKey,
                    onPickGallery = viewModel::importIcon,
                    onPickCameraFile = viewModel::importIconFile,
                    onSelectPreset = viewModel::setIconKey,
                )

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactChip(
                        label = stringResource(R.string.habit_reset),
                        filled = false,
                        onClick = viewModel::resetFields,
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                    CompactChip(
                        label = stringResource(R.string.save),
                        filled = true,
                        onClick = { viewModel.save(onBack) },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }

                if (state.canDelete) {
                    CompactChip(
                        label = stringResource(R.string.habit_delete),
                        filled = false,
                        onClick = { confirmDelete = true },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true,
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.habit_delete_confirm_title),
            body = stringResource(R.string.habit_delete_confirm_body),
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                viewModel.delete(onBack)
            },
        )
    }
    }
}

@Composable
private fun HabitIconPicker(
    iconKey: String,
    colorKey: String,
    onPickGallery: (android.net.Uri) -> Unit,
    onPickCameraFile: (String) -> Unit,
    onSelectPreset: (String) -> Unit,
) {
    val context = LocalContext.current
    val customSelected = HabitIcons.isCustomFileIcon(iconKey)
    var capturePath by rememberSaveable { mutableStateOf<String?>(null) }

    val pickGallery = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) onPickGallery(uri)
    }
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { ok ->
        val path = capturePath
        capturePath = null
        if (ok && !path.isNullOrBlank()) onPickCameraFile(path)
    }
    val requestCamera = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                context.getString(R.string.edit_item_icon_camera_denied),
                Toast.LENGTH_SHORT,
            ).show()
            return@rememberLauncherForActivityResult
        }
        val file = HabitIcons.createCaptureFile(context)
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
            val file = HabitIcons.createCaptureFile(context)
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

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (customSelected) {
                IconChoiceCell(
                    selected = true,
                    onClick = {},
                ) {
                    HabitOrb(
                        iconKey = iconKey,
                        tint = itemColor(colorKey),
                        diameter = 36.dp,
                    )
                }
            }
            HabitIconOptions.forEach { option ->
                val selected = iconKey == option.key || legacyMatches(iconKey, option.key)
                IconChoiceCell(
                    selected = selected,
                    onClick = { onSelectPreset(option.key) },
                ) {
                    Image(
                        painter = painterResource(option.resId),
                        contentDescription = option.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactChip(
                label = stringResource(R.string.edit_item_icon_upload),
                filled = false,
                onClick = { pickGallery.launch("image/*") },
                modifier = Modifier.weight(1f),
                compact = true,
            )
            CompactChip(
                label = stringResource(R.string.edit_item_icon_camera),
                filled = false,
                onClick = { launchCamera() },
                modifier = Modifier.weight(1f),
                compact = true,
            )
        }
    }
}

@Composable
private fun IconChoiceCell(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) colors.sun.copy(alpha = 0.28f)
                else if (colors.isDarkUi()) Color(0xFF2A2440)
                else Color.White.copy(alpha = 0.45f),
            )
            .then(
                if (selected) {
                    Modifier.border(2.dp, ProfileFormSun, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun HabitNumberField(
    label: String,
    text: String,
    onText: (String) -> Unit,
    values: List<Int>,
    selected: Int,
    onSelected: (Int) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    val ink = if (dark) colors.ink else ProfileFormInk
    val muted = if (dark) colors.muted else ProfileFormMuted
    val field = if (dark) Color(0xFF2A2440) else ProfileFormField
    val inset = if (dark) Color(0xFF3A3454) else Color.White.copy(alpha = 0.7f)
    LifeText(label, LifePlusType.section, color = ink)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(field)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(inset)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
    BasicTextField(
                value = text,
                onValueChange = onText,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = LifePlusType.body.copy(color = ink),
                cursorBrush = SolidColor(ink),
        modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) {
                            LifeText("0", LifePlusType.body, color = muted)
                        }
                        inner()
                    }
                },
            )
        }
        NumberWheelPicker(
            values = values,
            selected = selected,
            onSelected = onSelected,
            modifier = Modifier.width(88.dp),
            visibleCount = 3,
            itemHeight = 32.dp,
            valueColor = ink,
            bandColor = inset,
            captionColor = muted,
        )
    }
}

@Composable
private fun HabitEnabledSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val trackColor = when {
        !enabled -> if (colors.isDarkUi()) Color(0xFF3A3454) else ProfileFormTrack
        checked -> colors.sun
        else -> if (colors.isDarkUi()) Color(0xFF3A3454) else ProfileFormTrack
    }
    Box(
        Modifier
            .width(46.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
internal fun ConfirmDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Box(
        Modifier
            .fillMaxSize()
            .popupScrim()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .popupCard(RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(colors.glass.copy(alpha = 0.98f))
                .clickable(onClick = {})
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
                    compact = true,
                )
                CompactChip(
                    label = stringResource(R.string.confirm_delete),
                    filled = true,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
        }
    }
}

private fun legacyMatches(current: String, optionKey: String): Boolean = when (current) {
    "water" -> optionKey == "water_droplet"
    "coffee" -> optionKey == "coffee_cup"
    "cigarettes" -> optionKey == "cigarette"
    "reading" -> optionKey == "reading_book"
    "person" -> optionKey == "profile_user"
    "spark" -> optionKey == "star_achievement"
    "note" -> optionKey == "bell_reminder"
    "leaf" -> optionKey == "plant_sprout"
    else -> false
}
