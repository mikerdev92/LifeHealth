package com.health.lifeplus.ui.me

import androidx.compose.ui.draw.alpha
import com.health.lifeplus.ui.components.OnScreen
import com.health.lifeplus.ui.components.LiquidToggle
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.health.lifeplus.ui.theme.isDarkUi
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.PartTints
import com.health.lifeplus.ui.components.ambientTint
import com.health.lifeplus.ui.components.environmentTint
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.partTint
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.SettingsPageHeader
import com.health.lifeplus.ui.dashboard.ShiningSproutLogo
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.environmentBackgroundRes
import com.health.lifeplus.ui.theme.environmentLabel

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    viewModel: MeSettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var callGranted by remember { mutableStateOf(hasPermission(context, Manifest.permission.READ_CALL_LOG)) }
    var messageGranted by remember { mutableStateOf(hasPermission(context, Manifest.permission.READ_SMS)) }
    var stepsGranted by remember { mutableStateOf(hasStepsPermission(context)) }
    var notificationsGranted by remember { mutableStateOf(notificationsAllowed(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val calls = hasPermission(context, Manifest.permission.READ_CALL_LOG)
                val messages = hasPermission(context, Manifest.permission.READ_SMS)
                val steps = hasStepsPermission(context)
                val notifications = notificationsAllowed(context)
                callGranted = calls
                messageGranted = messages
                stepsGranted = steps
                notificationsGranted = notifications
                viewModel.setCallAccessEnabled(calls)
                viewModel.setMessageAccessEnabled(messages)
                viewModel.setStepSyncEnabled(steps)
                viewModel.setNotificationsEnabled(notifications)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = DashboardBarClearance),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.me_appearance),
            subtitle = stringResource(R.string.me_appearance_body),
            onBack = onBack,
        )

        SectionTitle(stringResource(R.string.appearance_example_ui))
        OnScreen(eager = true) { ExampleUiPreview(environment = prefs.environment) }

        SectionTitle(stringResource(R.string.appearance_environment))
        OnScreen(placeholderHeight = 200.dp) { EnvironmentPicker(
            selected = prefs.environment,
            onSelect = viewModel::setEnvironment,
        ) }

        SectionTitle(stringResource(R.string.appearance_ambient))
        // The living background runs only on High effects; below that the choice is locked.
        val ambientAvailable = com.health.lifeplus.ui.theme.LocalEffectsLevel.current == com.health.lifeplus.domain.EffectsLevel.HIGH
        OnScreen(placeholderHeight = 120.dp) { AmbientEffectPicker(
            selected = prefs.ambientEffect,
            onSelect = viewModel::setAmbientEffect,
            enabled = ambientAvailable,
        ) }

        SectionTitle(stringResource(R.string.appearance_effects))
        OnScreen(placeholderHeight = 420.dp) { EffectsSettingsSection() }

        SectionTitle(stringResource(R.string.settings_language))
        OnScreen(placeholderHeight = 64.dp) { LanguageRow(index = 0, showHeader = false) }

        SectionTitle(stringResource(R.string.appearance_access))
        OnScreen(placeholderHeight = 300.dp) { Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(22.dp)
                .partTint(PartTints.Access, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            AccessSwitchRow(
                label = stringResource(R.string.access_call),
                checked = callGranted,
                onCheckedChange = { openAppPermissionSettings(context) },
            )
            AccessSwitchRow(
                label = stringResource(R.string.access_message),
                checked = messageGranted,
                onCheckedChange = { openAppPermissionSettings(context) },
            )
            AccessSwitchRow(
                label = stringResource(R.string.access_steps),
                checked = stepsGranted,
                onCheckedChange = { openAppPermissionSettings(context) },
            )
            AccessSwitchRow(
                label = stringResource(R.string.access_notifications),
                checked = notificationsGranted,
                onCheckedChange = { openNotificationSettings(context) },
            )
        } }
    }
}

/** Living background effect for this profile; Auto matches the environment. One choice: radio buttons. */
@Composable
private fun AmbientEffectPicker(
    selected: com.health.lifeplus.data.preferences.AmbientEffect,
    onSelect: (com.health.lifeplus.data.preferences.AmbientEffect) -> Unit,
    enabled: Boolean = true,
) {
    val effects = com.health.lifeplus.data.preferences.AmbientEffect.entries
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .selectableGroup(),
    ) {
        if (!enabled) {
            LifeText(
                stringResource(R.string.appearance_ambient_needs_high),
                LifePlusType.caption,
                muted = true,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        effects.chunked(2).forEachIndexed { i, pair ->
            Row(
                Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pair.forEach { effect ->
                    AmbientRadioRow(
                        label = stringResource(ambientLabel(effect)),
                        selected = effect == selected,
                        onClick = { onSelect(effect) },
                        enabled = enabled,
                        tint = ambientTint(effect),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AmbientRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalLifePlusColors.current
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(14.dp))
            .partTint(tint, RoundedCornerShape(14.dp), selected = selected)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioDot(selected)
        LifeText(
            label,
            LifePlusType.label,
            color = if (selected) colors.ink else colors.muted,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun RadioDot(selected: Boolean) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (dark) 0.10f else 0.6f))
            .border(2.dp, if (selected) colors.sun else colors.muted.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(colors.sun),
            )
        }
    }
}

private fun ambientLabel(effect: com.health.lifeplus.data.preferences.AmbientEffect): Int = when (effect) {
    com.health.lifeplus.data.preferences.AmbientEffect.AUTO -> R.string.ambient_auto
    com.health.lifeplus.data.preferences.AmbientEffect.SNOW -> R.string.ambient_snow
    com.health.lifeplus.data.preferences.AmbientEffect.RAIN -> R.string.ambient_rain
    com.health.lifeplus.data.preferences.AmbientEffect.SHINE -> R.string.ambient_shine
    com.health.lifeplus.data.preferences.AmbientEffect.WIND -> R.string.ambient_wind
    com.health.lifeplus.data.preferences.AmbientEffect.PETALS -> R.string.ambient_petals
    com.health.lifeplus.data.preferences.AmbientEffect.OFF -> R.string.ambient_off
}

@Composable
private fun SectionTitle(text: String) {
    LifeText(text, LifePlusType.section, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun ExampleUiPreview(environment: AppEnvironment) {
    val colors = LocalLifePlusColors.current
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(shape)
            .border(1.dp, colors.glassBorder, shape),
    ) {
        Image(
            painter = painterResource(environmentBackgroundRes(environment)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.05f),
                        0.45f to colors.skyBottom.copy(alpha = 0.28f),
                        1f to colors.skyBottom.copy(alpha = 0.72f),
                    ),
                ),
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShiningSproutLogo(Modifier.size(36.dp))
                Column(Modifier.padding(start = 10.dp)) {
                    // Same page-name style as the real headers, in the previewed environment's look.
                    com.health.lifeplus.ui.dashboard.FancyPageTitle(
                        title = stringResource(R.string.app_name),
                        startSp = 18f,
                        environment = environment,
                    )
                    LifeText(stringResource(R.string.tagline), LifePlusType.caption, muted = true)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glass.copy(alpha = 0.88f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandIcon("water", Modifier.size(28.dp))
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    LifeText(com.health.lifeplus.domain.Labels.habitTitle("water", "Water"), LifePlusType.label)
                    LifeText("4 / 8 cups", LifePlusType.caption, muted = true)
                }
            }
        }
    }
}

@Composable
private fun EnvironmentPicker(
    selected: AppEnvironment,
    onSelect: (AppEnvironment) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppEnvironment.entries.forEach { environment ->
            val isSelected = environment == selected
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .width(108.dp)
                    .clip(shape)
                    .background(colors.glass.copy(alpha = 0.72f))
                    .partTint(environmentTint(environment), shape)
                    .then(
                        if (isSelected) Modifier.border(2.dp, colors.sun, shape)
                        else Modifier.border(1.dp, colors.glassBorder, shape),
                    )
                    .clickable { onSelect(environment) }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    Image(
                        painter = painterResource(environmentBackgroundRes(environment)),
                        contentDescription = environmentLabel(environment),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isSelected) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(colors.sun),
                            contentAlignment = Alignment.Center,
                        ) {
                            LifeText("✓", LifePlusType.caption, color = colors.onSun)
                        }
                    }
                }
                LifeText(environmentLabel(environment), LifePlusType.caption, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun AccessSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LifeText(label, LifePlusType.label, modifier = Modifier.weight(1f))
        LiquidToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun openAppPermissionSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    context.startActivity(intent)
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    context.startActivity(intent)
}

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun hasStepsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        hasPermission(context, Manifest.permission.ACTIVITY_RECOGNITION)

private fun notificationsAllowed(context: Context): Boolean {
    val manager = context.getSystemService(NotificationManager::class.java)
    val enabled = manager?.areNotificationsEnabled() ?: true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return enabled && hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
    }
    return enabled
}
