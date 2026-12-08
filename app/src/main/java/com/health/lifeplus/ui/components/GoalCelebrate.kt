package com.health.lifeplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.health.lifeplus.R
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class CelebratedGoal(
    val id: Long,
    val title: String,
    val iconKey: String,
    val colorKey: String,
)

fun completedGoals(items: List<PresentedItem>): List<CelebratedGoal> {
    return items
        .filter { item ->
            item.hasGoal && item.hasData && item.met == true && (item.percent ?: 0) >= 100
        }
        .map { CelebratedGoal(it.id, it.title, it.iconKey, it.colorKey) }
}

@Composable
fun GoalCelebrateHost(
    loading: Boolean,
    selectedDate: LocalDate,
    items: List<PresentedItem>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val completed = remember(items) { completedGoals(items) }
    val completedIds = remember(completed) { completed.map { it.id }.sorted() }
    var knownRaw by rememberSaveable(selectedDate) { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var shownGoals by remember { mutableStateOf<List<CelebratedGoal>>(emptyList()) }
    val motion = rememberMotionEnabled()

    LaunchedEffect(loading, selectedDate, completedIds) {
        if (loading) return@LaunchedEffect
        val knownIds = knownRaw
            .split(',')
            .mapNotNull { it.toLongOrNull() }
            .toSet()
        val newly = completed.filter { it.id !in knownIds }
        knownRaw = completedIds.joinToString(",")
        if (newly.isEmpty()) return@LaunchedEffect
        shownGoals = newly
        visible = true
        delay(if (motion) 1900L else 1100L)
        visible = false
    }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (visible) Modifier.blur(22.dp) else Modifier),
        ) {
            content()
        }
        if (visible && shownGoals.isNotEmpty()) {
            GoalCelebrateOverlay(
                goals = shownGoals,
                motion = motion,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCelebrateOverlay(
    goals: List<CelebratedGoal>,
    motion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    val enter = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val spoken = stringResource(
        R.string.celebrate_spoken,
        goals.joinToString(", ") { it.title },
    )
    LaunchedEffect(goals) {
        enter.snapTo(0f)
        burst.snapTo(0f)
        if (!motion) {
            enter.snapTo(1f)
            burst.snapTo(1f)
            return@LaunchedEffect
        }
        launch {
            enter.animateTo(1f, tween(380, easing = EaseOutCubic))
        }
        burst.animateTo(1f, tween(1800, easing = LinearEasing))
    }
    val particles = remember(goals) {
        val rng = Random(goals.hashCode() * 31)
        List(64) {
            CelebrateParticle(
                angle = rng.nextFloat() * 360f,
                speed = 0.22f + rng.nextFloat() * 0.7f,
                size = 4.5f + rng.nextFloat() * 7.5f,
                hue = listOf(
                    Color(0xFFFFE08A),
                    Color(0xFFFFC56A),
                    Color(0xFFFF8A4A),
                    Color(0xFF8ED4A8),
                    Color(0xFF6EC8FF),
                    Color(0xFFD0C0FF),
                    Color.White,
                )[rng.nextInt(7)],
            )
        }
    }

    Box(
        modifier.semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.34f + 0.28f * enter.value }
                .background(
                    Brush.radialGradient(
                        0f to Color(0x88FFC56A),
                        0.42f to Color(0x66120E0C),
                        1f to Color(0xAA120E0C),
                    ),
                ),
        )
        if (motion) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.40f
                val travel = size.minDimension * 0.85f
                particles.forEach { particle ->
                    val t = burst.value
                    val rad = Math.toRadians(particle.angle.toDouble())
                    val drift = t * travel * particle.speed
                    val x = cx + cos(rad).toFloat() * drift
                    val y = cy + sin(rad).toFloat() * drift + t * t * size.height * 0.14f
                    val alpha = ((1f - t) * 1.1f).coerceIn(0f, 1f)
                    drawCircle(
                        color = particle.hue.copy(alpha = alpha),
                        radius = particle.size * (0.85f + 0.45f * (1f - t)),
                        center = Offset(x, y),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = enter.value
                    scaleX = 0.9f + 0.1f * enter.value
                    scaleY = 0.9f + 0.1f * enter.value
                }
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LifeText(
                stringResource(R.string.celebrate_title),
                LifePlusType.display.copy(
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(
                        color = Color(0xAAFFC56A),
                        blurRadius = 28f,
                    ),
                ),
                color = colors.sun,
            )
            LifeText(
                stringResource(R.string.celebrate_body),
                LifePlusType.section.copy(textAlign = TextAlign.Center),
                color = Color.White,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                goals.forEach { goal ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        HabitOrb(
                            iconKey = goal.iconKey,
                            tint = itemColor(goal.colorKey),
                            diameter = 48.dp,
                        )
                        LifeText(
                            goal.title,
                            LifePlusType.label.copy(
                                shadow = Shadow(color = Color.Black, blurRadius = 10f),
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class CelebrateParticle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val hue: Color,
)
