package com.health.lifeplus.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.LockCredentialKind
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.SunsetSky
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType

@Composable
fun LockScreen(
    lockKind: LockCredentialKind,
    pinEnabled: Boolean,
    patternEnabled: Boolean,
    onPinEntered: (String) -> Boolean,
    onPatternEntered: (List<Int>) -> Boolean,
    onUnlocked: () -> Unit,
) {
    var digits by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    var patternReset by remember { mutableIntStateOf(0) }
    var mode by rememberSaveable {
        mutableStateOf(
            when {
                lockKind == LockCredentialKind.PATTERN && patternEnabled -> LockCredentialKind.PATTERN
                pinEnabled -> LockCredentialKind.PIN
                patternEnabled -> LockCredentialKind.PATTERN
                else -> LockCredentialKind.PIN
            },
        )
    }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailable = remember {
        activity?.let {
            BiometricManager.from(it).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } == true
    }
    val canSwitch = pinEnabled && patternEnabled
    Box(Modifier.fillMaxSize()) {
        SunsetSky(Modifier.fillMaxSize())
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .glassSurface(22.dp)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LifeText(stringResource(R.string.lock_title), LifePlusType.title)
                LifeText(
                    when {
                        error && mode == LockCredentialKind.PATTERN ->
                            stringResource(R.string.lock_pattern_wrong)
                        error -> stringResource(R.string.lock_wrong)
                        mode == LockCredentialKind.PATTERN -> stringResource(R.string.lock_pattern_hint)
                        else -> stringResource(R.string.lock_hint)
                    },
                    LifePlusType.body,
                    muted = !error,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                )
                if (canSwitch) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactLockModeChip(
                            label = stringResource(R.string.lock_mode_pin),
                            selected = mode == LockCredentialKind.PIN,
                            onClick = {
                                mode = LockCredentialKind.PIN
                                error = false
                                digits = ""
                            },
                        )
                        CompactLockModeChip(
                            label = stringResource(R.string.lock_mode_pattern),
                            selected = mode == LockCredentialKind.PATTERN,
                            onClick = {
                                mode = LockCredentialKind.PATTERN
                                error = false
                                digits = ""
                                patternReset++
                            },
                        )
                    }
                }
                if (mode == LockCredentialKind.PATTERN && patternEnabled) {
                    PatternLockPad(
                        minPoints = 4,
                        resetToken = patternReset,
                        onPatternComplete = { dots ->
                            if (onPatternEntered(dots)) {
                                onUnlocked()
                            } else {
                                error = true
                                patternReset++
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else if (pinEnabled) {
                    PinDots(filled = digits.length)
                    PinPad(
                        onDigit = { digit ->
                            if (digits.length < 6) {
                                digits += digit
                                error = false
                            }
                        },
                        onClear = {
                            digits = ""
                            error = false
                        },
                        onConfirm = {
                            if (digits.length == 6 && onPinEntered(digits)) {
                                onUnlocked()
                            } else {
                                error = true
                                digits = ""
                            }
                        },
                        confirmReady = digits.length == 6,
                    )
                }
                if (biometricAvailable && activity != null && (pinEnabled || patternEnabled)) {
                    LifeText(
                        stringResource(R.string.lock_biometric),
                        LifePlusType.section,
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .clickable { showBiometric(activity, onUnlocked) },
                    )
                }
            }
        }
    }
}

private fun showBiometric(activity: FragmentActivity, onUnlocked: () -> Unit) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onUnlocked()
            }
        },
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_biometric_title))
            .setSubtitle(activity.getString(R.string.lock_biometric_subtitle))
            .setNegativeButtonText(activity.getString(R.string.cancel))
            .build(),
    )
}

@Composable
private fun CompactLockModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(4.dp)
            .glassSurface(14.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        LifeText(label, LifePlusType.caption, muted = !selected)
    }
}

@Composable
private fun PinDots(filled: Int) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier.padding(top = 4.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(6) { index ->
            val on = index < filled
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (on) colors.sun else Color.Transparent)
                    .border(1.5.dp, colors.sun, CircleShape),
            )
        }
    }
}

@Composable
private fun PinPad(
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onConfirm: () -> Unit,
    confirmReady: Boolean,
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { digit ->
                    PinKey(
                        label = digit,
                        kind = PinKeyKind.Number,
                        onClick = { onDigit(digit) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PinKey(
                label = stringResource(R.string.lock_clear),
                kind = PinKeyKind.Clear,
                onClick = onClear,
                modifier = Modifier.weight(1f),
            )
            PinKey(
                label = "0",
                kind = PinKeyKind.Number,
                onClick = { onDigit("0") },
                modifier = Modifier.weight(1f),
            )
            PinKey(
                label = stringResource(R.string.confirm),
                kind = PinKeyKind.Confirm,
                emphasized = confirmReady,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private enum class PinKeyKind { Number, Clear, Confirm }

@Composable
private fun PinKey(
    label: String,
    kind: PinKeyKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    val shape = RoundedCornerShape(16.dp)
    val surface = when {
        kind == PinKeyKind.Confirm && emphasized -> Modifier.background(
            Brush.verticalGradient(listOf(Color(0xFFFFE7B5), colors.sun, Color(0xFFE09030))),
        )
        kind == PinKeyKind.Confirm -> Modifier.background(if (dark) Color(0xFF3A2E22) else Color(0xFFFFE0B2))
        kind == PinKeyKind.Clear -> Modifier.background(if (dark) Color(0xFF2A2440) else Color.White)
        dark -> Modifier.background(Color(0xFF2A2440))
        else -> Modifier.background(Color.White)
    }
    val border = when (kind) {
        PinKeyKind.Confirm -> colors.sun
        PinKeyKind.Clear -> colors.sun.copy(alpha = 0.85f)
        PinKeyKind.Number -> colors.sun.copy(alpha = 0.7f)
    }
    val textColor = when {
        kind == PinKeyKind.Confirm && emphasized -> colors.onSun
        kind == PinKeyKind.Confirm -> colors.ink
        dark -> colors.ink
        else -> Color(0xFF3D3428)
    }
    Box(
        modifier
            .height(52.dp)
            .clip(shape)
            .then(surface)
            .border(1.5.dp, border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(
            label,
            if (kind == PinKeyKind.Number) LifePlusType.section else LifePlusType.label,
            color = textColor,
            maxLines = 1,
        )
    }
}