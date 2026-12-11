package com.health.lifeplus.ui.lock

import com.health.lifeplus.ui.components.GlassBackdropHost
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.health.lifeplus.ui.components.GlossyButtonSurface
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glossyButtonInk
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
    var chosenMode by rememberSaveable { mutableStateOf<LockCredentialKind?>(null) }
    // Pick the method from the live settings, so a pattern-only lock never shows the PIN pad
    // while preferences are still loading.
    val mode = when {
        chosenMode == LockCredentialKind.PATTERN && patternEnabled -> LockCredentialKind.PATTERN
        chosenMode == LockCredentialKind.PIN && pinEnabled -> LockCredentialKind.PIN
        lockKind == LockCredentialKind.PATTERN && patternEnabled -> LockCredentialKind.PATTERN
        pinEnabled -> LockCredentialKind.PIN
        patternEnabled -> LockCredentialKind.PATTERN
        else -> LockCredentialKind.PIN
    }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailable = remember(activity) { activity?.let(::deviceBiometricsReady) == true }
    val hasCredential = pinEnabled || patternEnabled
    val unlock by rememberUpdatedState(onUnlocked)
    val fallbackLabel = stringResource(
        if (mode == LockCredentialKind.PATTERN) R.string.lock_use_pattern else R.string.lock_use_pin,
    )
    var biometricOffered by rememberSaveable { mutableStateOf(false) }
    // Open the phone's own fingerprint / face prompt straight away (once per screen).
    LaunchedEffect(biometricAvailable, hasCredential) {
        if (biometricAvailable && hasCredential && activity != null && !biometricOffered) {
            biometricOffered = true
            showBiometric(activity, fallbackLabel) { unlock() }
        }
    }
    val canSwitch = pinEnabled && patternEnabled
    GlassBackdropHost(Modifier.fillMaxSize(), background = { SunsetSky(it) }) {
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
                    color = if (error) PatternErrorColor else null,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                )
                if (canSwitch) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactLockModeChip(
                            label = stringResource(R.string.lock_mode_pin),
                            selected = mode == LockCredentialKind.PIN,
                            onClick = {
                                chosenMode = LockCredentialKind.PIN
                                error = false
                                digits = ""
                            },
                        )
                        CompactLockModeChip(
                            label = stringResource(R.string.lock_mode_pattern),
                            selected = mode == LockCredentialKind.PATTERN,
                            onClick = {
                                chosenMode = LockCredentialKind.PATTERN
                                error = false
                                digits = ""
                            },
                        )
                    }
                }
                if (mode == LockCredentialKind.PATTERN && patternEnabled) {
                    PatternLockPad(
                        minPoints = 4,
                        onPatternComplete = { dots ->
                            if (onPatternEntered(dots)) {
                                error = false
                                onUnlocked()
                                true
                            } else {
                                error = true
                                false
                            }
                        },
                        modifier = Modifier.padding(top = 4.dp),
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
                if (biometricAvailable && activity != null && hasCredential) {
                    BiometricButton(
                        label = stringResource(R.string.lock_biometric),
                        onClick = { showBiometric(activity, fallbackLabel) { unlock() } },
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}

/** Fingerprint or face, whichever the phone has set up (class 3 "strong" or class 2 "weak"). */
private const val DEVICE_BIOMETRICS =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

private fun deviceBiometricsReady(activity: FragmentActivity): Boolean =
    BiometricManager.from(activity).canAuthenticate(DEVICE_BIOMETRICS) == BiometricManager.BIOMETRIC_SUCCESS

private fun showBiometric(activity: FragmentActivity, fallbackLabel: String, onUnlocked: () -> Unit) {
    if (activity.isFinishing || activity.isDestroyed) return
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
    runCatching {
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(com.health.lifeplus.data.text.AppText.string(activity, R.string.lock_biometric_title))
                .setSubtitle(com.health.lifeplus.data.text.AppText.string(activity, R.string.lock_biometric_subtitle))
                .setAllowedAuthenticators(DEVICE_BIOMETRICS)
                .setConfirmationRequired(false)
                .setNegativeButtonText(fallbackLabel)
                .build(),
        )
    }
}

@Composable
private fun BiometricButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlossyButtonSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        filled = false,
        shape = RoundedCornerShape(18.dp),
        minHeight = 50.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        contentDescription = label,
    ) {
        val ink = glossyButtonInk(false)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FingerprintGlyph(ink)
            LifeText(label, LifePlusType.label, color = ink, maxLines = 1)
        }
    }
}

/** Simple fingerprint mark: nested arcs, drawn so it follows the theme ink. */
@Composable
private fun FingerprintGlyph(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        val c = Offset(size.width / 2f, size.height * 0.58f)
        listOf(0.18f, 0.32f, 0.46f).forEachIndexed { i, f ->
            val r = size.minDimension * f
            drawArc(
                color = color,
                startAngle = 200f - i * 8f,
                sweepAngle = 140f + i * 16f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = stroke,
            )
        }
        drawLine(color, Offset(c.x, c.y - size.minDimension * 0.06f), Offset(c.x, c.y + size.minDimension * 0.30f), 1.8.dp.toPx(), StrokeCap.Round)
    }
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
    val filled = kind == PinKeyKind.Confirm && emphasized
    GlossyButtonSurface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        filled = filled,
        shape = RoundedCornerShape(16.dp),
        minHeight = 52.dp,
        contentPadding = PaddingValues(horizontal = 4.dp),
        contentDescription = label,
    ) {
        LifeText(
            label,
            if (kind == PinKeyKind.Number) LifePlusType.section else LifePlusType.label,
            color = glossyButtonInk(filled),
            maxLines = 1,
        )
    }
}