package com.health.lifeplus.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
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

/** Full-screen celebrate layer — blocks all input until it finishes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalCelebrateOverlay(
    visible: Boolean,
    goals: List<CelebratedGoal>,
    motion: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {},
) {
    if (!visible || goals.isEmpty()) return
    BackHandler(enabled = true) { /* block back until overlay ends */ }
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
        modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                // Ignore taps during the first moment so a habit tap doesn't close it at once.
                onClick = { if (enter.value >= 1f) onDismiss() },
            )
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.45f + 0.55f * enter.value }
                .background(
                    // Dark, warm dim over the whole screen so white text always reads.
                    Brush.verticalGradient(
                        0f to Color(0xE60B0806),
                        0.5f to Color(0xD91A120B),
                        1f to Color(0xE60B0806),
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
        // No card: the message sits right on the dimmed screen, lit by a soft glow.
        val textShadow = Shadow(color = Color(0xCC000000), offset = Offset(0f, 2f), blurRadius = 12f)
        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = enter.value
                    translationY = (1f - enter.value) * 24.dp.toPx()
                }
                .padding(horizontal = 28.dp)
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LifeText(
                pluralStringResource(R.plurals.celebrate_kicker, goals.size, goals.size).uppercase(),
                LifePlusType.label.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(color = Color(0x99FF9A3C), blurRadius = 14f),
                ),
                color = Color(0xFFFFD27A),
            )
            FlowRow(
                modifier = Modifier.padding(top = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val single = goals.size == 1
                goals.forEach { goal ->
                    val tint = itemColor(goal.colorKey)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(if (single) 132.dp else 92.dp)
                                .background(
                                    Brush.radialGradient(
                                        0f to tint.copy(alpha = 0.55f),
                                        0.45f to tint.copy(alpha = 0.22f),
                                        1f to Color.Transparent,
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            HabitOrb(
                                iconKey = goal.iconKey,
                                tint = tint,
                                diameter = if (single) 76.dp else 54.dp,
                            )
                        }
                        LifeText(
                            goal.title,
                            (if (single) LifePlusType.display.copy(fontSize = 32.sp) else LifePlusType.section)
                                .copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, shadow = textShadow),
                            color = Color.White,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            LifeText(
                pluralStringResource(R.plurals.celebrate_line, goals.size),
                LifePlusType.body.copy(textAlign = TextAlign.Center, shadow = textShadow),
                color = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

private data class CelebrateParticle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val hue: Color,
)
