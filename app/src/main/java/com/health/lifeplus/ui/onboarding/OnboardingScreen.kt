package com.health.lifeplus.ui.onboarding

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.theme.LifePlusType
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PageInk = Color(0xFF2C241C)
private val PageMuted = Color(0xFF8A7B70)
private val PageSun = Color(0xFFF2B35A)
private val PageField = Color(0xFFF4F1EE)
private val PageTrack = Color(0xFFE7E1DB)

@Composable
fun OnboardingRoute(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnboardingScreen(
        state = state,
        onBack = viewModel::back,
        onNext = viewModel::next,
        onSkip = viewModel::skip,
        onName = viewModel::setName,
        onGender = viewModel::setGender,
        onHeight = viewModel::setHeight,
        onWeight = viewModel::setWeight,
        onBlood = viewModel::setBlood,
        onNudgeYear = viewModel::nudgeBirthYear,
        onNudgeMonth = viewModel::nudgeBirthMonth,
        onNudgeDay = viewModel::nudgeBirthDay,
        onEnterDashboard = {
            viewModel.enterDashboard()
            onFinished()
        },
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onName: (String) -> Unit,
    onGender: (String) -> Unit,
    onHeight: (String) -> Unit,
    onWeight: (String) -> Unit,
    onBlood: (String) -> Unit,
    onNudgeYear: (Int) -> Unit,
    onNudgeMonth: (Int) -> Unit,
    onNudgeDay: (Int) -> Unit,
    onEnterDashboard: () -> Unit,
) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        if (state.phase == ProfileCreatePhase.SUCCESS) {
            ProfileSuccess(
                name = state.name.trim(),
                onEnterDashboard = onEnterDashboard,
            )
        } else {
            ProfileForm(
                state = state,
                onBack = onBack,
                onNext = onNext,
                onSkip = onSkip,
                onName = onName,
                onGender = onGender,
                onHeight = onHeight,
                onWeight = onWeight,
                onBlood = onBlood,
                onNudgeYear = onNudgeYear,
                onNudgeMonth = onNudgeMonth,
                onNudgeDay = onNudgeDay,
            )
        }
    }
}

@Composable
private fun ProfileForm(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onName: (String) -> Unit,
    onGender: (String) -> Unit,
    onHeight: (String) -> Unit,
    onWeight: (String) -> Unit,
    onBlood: (String) -> Unit,
    onNudgeYear: (Int) -> Unit,
    onNudgeMonth: (Int) -> Unit,
    onNudgeDay: (Int) -> Unit,
) {
    val canContinue = state.step != 0 || state.name.isNotBlank()
    val busy = state.phase == ProfileCreatePhase.SAVING
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().weight(1f)) {
            StepProgress(step = state.step)
            LifeText(
                stringResource(R.string.profile_create_step, state.step + 1, PROFILE_STEP_COUNT),
                LifePlusType.caption,
                color = PageMuted,
                modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
            )
            AnimatedContent(
                targetState = state.step,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally { full -> if (forward) full / 3 else -full / 3 } + fadeIn()
                    val exit = slideOutHorizontally { full -> if (forward) -full / 3 else full / 3 } + fadeOut()
                    enter togetherWith exit
                },
                label = "profileStep",
            ) { step ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (step) {
                        0 -> NameStep(state.name, onName)
                        1 -> BirthdayStep(state, onNudgeYear, onNudgeMonth, onNudgeDay)
                        2 -> GenderStep(state.gender, onGender)
                        3 -> MeasureStep(
                            title = stringResource(R.string.profile_create_height_title),
                            value = state.heightCm,
                            unit = stringResource(R.string.profile_create_cm),
                            onValue = onHeight,
                        )
                        4 -> MeasureStep(
                            title = stringResource(R.string.profile_create_weight_title),
                            value = state.weightKg,
                            unit = stringResource(R.string.profile_create_kg),
                            onValue = onWeight,
                        )
                        else -> BloodStep(state.bloodGroup, onBlood)
                    }
                }
            }
        }
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.step > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(stringResource(R.string.back), onBack, enabled = !busy)
                    TextButton(stringResource(R.string.profile_create_skip), onSkip, enabled = !busy)
                }
            }
            PrimaryButton(
                label = stringResource(R.string.profile_create_continue),
                enabled = canContinue && !busy,
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun StepProgress(step: Int) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(PROFILE_STEP_COUNT) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (index <= step) PageSun else PageTrack),
            )
        }
    }
}

@Composable
private fun NameStep(name: String, onName: (String) -> Unit) {
    LifeText(
        stringResource(R.string.profile_create_name_title),
        LifePlusType.title,
        color = PageInk,
        modifier = Modifier.semantics { heading() },
    )
    FieldBox {
        BasicTextField(
            value = name,
            onValueChange = onName,
            textStyle = LifePlusType.title.copy(color = PageInk),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box {
                    if (name.isEmpty()) {
                        LifeText(stringResource(R.string.profile_edit_name), LifePlusType.title, color = PageMuted)
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun BirthdayStep(
    state: OnboardingUiState,
    onYear: (Int) -> Unit,
    onMonth: (Int) -> Unit,
    onDay: (Int) -> Unit,
) {
    val locale = Locale.getDefault()
    LifeText(
        stringResource(R.string.profile_create_birthday_title),
        LifePlusType.title,
        color = PageInk,
        modifier = Modifier.semantics { heading() },
    )
    LifeText(stringResource(R.string.profile_create_optional), LifePlusType.caption, color = PageMuted)
    NudgeRow(
        label = stringResource(R.string.profile_create_year),
        value = state.birthYear?.toString() ?: "—",
        onNudge = onYear,
    )
    NudgeRow(
        label = stringResource(R.string.profile_create_month),
        value = state.birthMonth?.let { Month.of(it).getDisplayName(TextStyle.FULL, locale) } ?: "—",
        onNudge = onMonth,
    )
    NudgeRow(
        label = stringResource(R.string.profile_create_day),
        value = state.birthDay?.toString() ?: "—",
        onNudge = onDay,
    )
}

@Composable
private fun GenderStep(selected: String?, onSelect: (String) -> Unit) {
    LifeText(
        stringResource(R.string.profile_create_gender_title),
        LifePlusType.title,
        color = PageInk,
        modifier = Modifier.semantics { heading() },
    )
    LifeText(stringResource(R.string.profile_create_optional), LifePlusType.caption, color = PageMuted)
    listOf(
        "female" to R.string.profile_gender_female,
        "male" to R.string.profile_gender_male,
        "other" to R.string.profile_gender_other,
    ).forEach { (key, label) ->
        ChoiceRow(
            label = stringResource(label),
            selected = selected == key,
            onClick = { onSelect(key) },
        )
    }
}

@Composable
private fun MeasureStep(
    title: String,
    value: String,
    unit: String,
    onValue: (String) -> Unit,
) {
    LifeText(title, LifePlusType.title, color = PageInk, modifier = Modifier.semantics { heading() })
    LifeText(stringResource(R.string.profile_create_optional), LifePlusType.caption, color = PageMuted)
    FieldBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = value,
                onValueChange = onValue,
                textStyle = LifePlusType.title.copy(color = PageInk),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            LifeText("0", LifePlusType.title, color = PageMuted)
                        }
                        inner()
                    }
                },
            )
            LifeText(unit, LifePlusType.section, color = PageMuted)
        }
    }
}

@Composable
private fun BloodStep(selected: String?, onSelect: (String) -> Unit) {
    LifeText(
        stringResource(R.string.profile_create_blood_title),
        LifePlusType.title,
        color = PageInk,
        modifier = Modifier.semantics { heading() },
    )
    LifeText(stringResource(R.string.profile_create_optional), LifePlusType.caption, color = PageMuted)
    val types = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        types.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { type ->
                    ChoiceRow(
                        label = type,
                        selected = selected == type,
                        onClick = { onSelect(type) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NudgeRow(label: String, value: String, onNudge: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PageField)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LifeText(label, LifePlusType.caption, color = PageMuted, modifier = Modifier.weight(1f).padding(start = 8.dp))
        StepperButton("−") { onNudge(-1) }
        LifeText(
            value,
            LifePlusType.label,
            color = PageInk,
            modifier = Modifier.padding(horizontal = 12.dp).widthIn(min = 88.dp),
        )
        StepperButton("+") { onNudge(1) }
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) PageSun else PageField)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(label, LifePlusType.label, color = PageInk)
    }
}

@Composable
private fun FieldBox(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(PageField)
            .padding(horizontal = 16.dp, vertical = 18.dp),
    ) {
        content()
    }
}

@Composable
private fun StepperButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(label, LifePlusType.section, color = PageInk)
    }
}

@Composable
private fun TextButton(label: String, onClick: () -> Unit, enabled: Boolean) {
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        LifeText(label, LifePlusType.label, color = if (enabled) PageMuted else PageTrack)
    }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) PageSun else PageTrack)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(label, LifePlusType.label, color = PageInk)
    }
}

@Composable
private fun ProfileSuccess(name: String, onEnterDashboard: () -> Unit) {
    val motion = rememberMotionEnabled()
    val pop = remember { Animatable(if (motion) 0f else 1f) }
    val check = remember { Animatable(if (motion) 0f else 1f) }
    val burst = remember { Animatable(if (motion) 0f else 1f) }
    val text = remember { Animatable(if (motion) 0f else 1f) }
    val particles = remember {
        val rng = Random(7)
        List(72) {
            SuccessBit(
                angle = rng.nextFloat() * 360f,
                speed = 0.35f + rng.nextFloat() * 0.85f,
                size = 5f + rng.nextFloat() * 8f,
                color = listOf(
                    Color(0xFFF2B35A),
                    Color(0xFFFF8A4A),
                    Color(0xFF6EC8FF),
                    Color(0xFF8ED4A8),
                    Color(0xFFE878A0),
                    Color(0xFFD0C0FF),
                )[rng.nextInt(6)],
            )
        }
    }
    LaunchedEffect(motion) {
        if (motion) {
            launch { burst.animateTo(1f, tween(1600, easing = LinearEasing)) }
            pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
            launch { check.animateTo(1f, tween(420, easing = EaseOutCubic)) }
            text.animateTo(1f, tween(420, easing = EaseOutCubic))
            delay(1_600)
        } else {
            delay(700)
        }
        onEnterDashboard()
    }
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.38f
            val travel = size.minDimension * 0.72f
            particles.forEach { bit ->
                val t = burst.value
                val rad = Math.toRadians(bit.angle.toDouble())
                val drift = t * travel * bit.speed
                val x = cx + cos(rad).toFloat() * drift
                val y = cy + sin(rad).toFloat() * drift + t * t * size.height * 0.08f
                drawCircle(
                    color = bit.color.copy(alpha = (1f - t).coerceIn(0f, 1f)),
                    radius = bit.size * (1.1f - 0.35f * t),
                    center = Offset(x, y),
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
                Canvas(
                    Modifier
                        .size(132.dp)
                        .graphicsLayer {
                            scaleX = 0.6f + 0.4f * pop.value
                            scaleY = 0.6f + 0.4f * pop.value
                            alpha = pop.value
                        },
                ) {
                    drawCircle(color = PageSun)
                    drawCircle(color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 8.dp.toPx()))
                    val progress = check.value
                    val start = Offset(size.width * 0.30f, size.height * 0.52f)
                    val mid = Offset(size.width * 0.44f, size.height * 0.66f)
                    val end = Offset(size.width * 0.72f, size.height * 0.36f)
                    if (progress > 0f) {
                        val first = progress.coerceAtMost(0.45f) / 0.45f
                        drawLine(
                            color = Color.White,
                            start = start,
                            end = Offset(
                                start.x + (mid.x - start.x) * first,
                                start.y + (mid.y - start.y) * first,
                            ),
                            strokeWidth = 8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    if (progress > 0.45f) {
                        val second = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
                        drawLine(
                            color = Color.White,
                            start = mid,
                            end = Offset(
                                mid.x + (end.x - mid.x) * second,
                                mid.y + (end.y - mid.y) * second,
                            ),
                            strokeWidth = 8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
            LifeText(
                stringResource(R.string.profile_create_congrats),
                LifePlusType.display.copy(textAlign = TextAlign.Center),
                color = PageInk,
                modifier = Modifier
                    .padding(top = 28.dp)
                    .graphicsLayer {
                        alpha = text.value
                        translationY = (1f - text.value) * 24.dp.toPx()
                    },
            )
            LifeText(
                stringResource(R.string.profile_create_congrats_body, name),
                LifePlusType.body.copy(textAlign = TextAlign.Center),
                color = PageMuted,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .graphicsLayer { alpha = text.value },
            )
            BrandIcon(
                "leaf",
                Modifier
                    .padding(top = 22.dp)
                    .size(42.dp)
                    .graphicsLayer {
                        alpha = text.value
                        scaleX = 0.8f + 0.2f * text.value
                        scaleY = 0.8f + 0.2f * text.value
                    },
            )
        }
    }
}

private data class SuccessBit(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
)
