package com.health.lifeplus.ui.dashboard

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.DashboardIconButton
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.me.AccessSwitchRow
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun PhoneAccessPromptOverlay(
    viewModel: PhoneAccessPromptViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshAndSync()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val visible = state.visible
    BackHandler(enabled = visible) {
        viewModel.dismissForSession()
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.46f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(320)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PhoneAccessPromptSheet(
                access = state.access,
                onAllowCallsSms = {
                    if (state.access.calls && state.access.messages) {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(android.net.Uri.fromParts("package", context.packageName, null)),
                        )
                    } else permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_CALL_LOG,
                            Manifest.permission.READ_SMS,
                        ),
                    )
                },
                onAllowUsage = {
                    context.startActivity(viewModel.usageAccessSettingsIntent())
                },
                onDismiss = viewModel::dismissForSession,
            )
        }
    }
}

@Composable
private fun PhoneAccessPromptSheet(
    access: PhoneAccessState,
    onAllowCallsSms: () -> Unit,
    onAllowUsage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Column(
        Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .glassSurface(24.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                LifeText(stringResource(R.string.stats_phone_access_title), LifePlusType.section)
                LifeText(
                    stringResource(R.string.stats_phone_access_body),
                    LifePlusType.caption,
                    muted = true,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            DashboardIconButton(
                icon = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.close),
                onClick = onDismiss,
                container = colors.track,
                iconTint = Color.White,
                diameter = 32.dp,
            )
        }
        // Same switches as Appearance → Access.
        Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(22.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            AccessSwitchRow(
                label = stringResource(R.string.access_call),
                checked = access.calls,
                onCheckedChange = { onAllowCallsSms() },
            )
            AccessSwitchRow(
                label = stringResource(R.string.access_message),
                checked = access.messages,
                onCheckedChange = { onAllowCallsSms() },
            )
            AccessSwitchRow(
                label = stringResource(R.string.access_screen_on),
                checked = access.screen,
                onCheckedChange = { onAllowUsage() },
            )
        }
    }
}
