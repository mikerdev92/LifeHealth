package com.health.lifeplus.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
                    LifeText("•".repeat(digits.length.coerceAtMost(6)), LifePlusType.display)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 16.dp),
                    ) {
                        (1..9).forEach { n ->
                            PinKey(n.toString()) {
                                if (digits.length < 6) digits += n
                                if (digits.length == 6 && onPinEntered(digits)) {
                                    onUnlocked()
                                } else if (digits.length == 6) {
                                    error = true
                                    digits = ""
                                }
                            }
                        }
                        PinKey(stringResource(R.string.lock_clear)) {
                            digits = ""
                            error = false
                        }
                        PinKey("0") {
                            if (digits.length < 6) digits += "0"
                            if (digits.length == 6 && onPinEntered(digits)) {
                                onUnlocked()
                            } else if (digits.length == 6) {
                                error = true
                                digits = ""
                            }
                        }
                    }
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
private fun PinKey(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(4.dp)
            .glassSurface(16.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(label, LifePlusType.section)
    }
}