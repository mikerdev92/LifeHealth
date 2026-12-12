package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.loopFloat
import com.health.lifeplus.ui.components.OnScreen
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.ui.theme.LocalAppEnvironment
import com.health.lifeplus.ui.theme.titleLook
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.health.lifeplus.ui.theme.isDarkUi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.readableMuted

@Composable
fun SettingsPageHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showLogo: Boolean = false,
) {
    // Settings pages: just the page name, with a plain back arrow on the left (no logo, no description).
    // Built and drawn only while on screen, like every other part of the page.
    OnScreen(modifier, eager = true, placeholderHeight = 56.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .riseIn(0)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (onBack != null) {
                PageBackIcon(onBack)
            }
            if (showLogo) {
                ShiningSproutLogo(Modifier.size(52.dp))
            }
            FancyPageTitle(
                title,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
        }
    }
}

/**
 * Page name: bold display type filled with a slowly drifting sunset gradient,
 * a soft warm glow behind the letters and a short gradient accent underline.
 */
@Composable
fun FancyPageTitle(
    title: String,
    modifier: Modifier = Modifier,
    startSp: Float = 22f,
    environment: AppEnvironment? = null,
) {
    val colors = LocalLifePlusColors.current
    val dark = environment?.usesDarkTheme ?: colors.isDarkUi()
    val motion = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "titleFlow")
    val flow by transition.loopFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "titleFlowX",
        rest = 0.3f,
    )
    val look = titleLook(environment ?: LocalAppEnvironment.current, dark)
    val palette = look.colors
    val span = 520f
    Column(modifier) {
        // Start at 22sp and step down until the whole name fits on one line.
        var fontSize by remember(title, startSp) { mutableStateOf(startSp) }
        val base = LifePlusType.title.copy(
            fontSize = fontSize.sp,
            lineHeight = (fontSize + 8f).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
        )
        Box {
            // Contrast outline behind the letters so the gradient reads on every background.
            BasicText(
                text = title,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                style = base.copy(
                    color = look.outline,
                    drawStyle = Stroke(width = 5f, join = StrokeJoin.Round),
                    shadow = Shadow(color = look.glow, offset = Offset(0f, 2f), blurRadius = 12f),
                ),
            )
            BasicText(
                text = title,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                onTextLayout = { layout ->
                    if (layout.hasVisualOverflow && fontSize > 12f) fontSize -= 1f
                },
                // Plain glyphs, then the moving gradient painted onto them (SrcIn) while drawing:
                // the text is never re-laid-out or recomposed per frame.
                style = base.copy(color = Color.Black),
                modifier = Modifier
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val shift = if (motion) flow else 0.3f
                        drawRect(
                            Brush.linearGradient(
                                colors = palette,
                                start = Offset(-span * shift, 0f),
                                end = Offset(span - span * shift + span * 0.6f, 40f),
                                tileMode = TileMode.Mirror,
                            ),
                            blendMode = BlendMode.SrcIn,
                        )
                    },
            )
        }
        Box(
            Modifier
                .padding(top = 2.dp)
                .width((44f * startSp / 22f).dp)
                .height((4f * startSp / 22f).coerceAtLeast(3f).dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(palette[1], palette[2], palette[2].copy(alpha = 0f)),
                    ),
                ),
        )
    }
}

@Composable
fun ShiningSproutLogo(modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "logoShine")
    val shine by transition.loopFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shineSweep",
        rest = 0.35f,
    )
    val pulse by transition.loopFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "logoPulse",
        rest = 1f,
    )
    // Read only while drawing (lambdas), so each frame redraws without recomposing.
    val scale = { if (motion) pulse else 1f }
    val sweep = { if (motion) shine else 0.35f }

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale()
                scaleY = scale()
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val band = size.width * 0.42f
                val x = -band + (size.width + band * 2f) * sweep()
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.15f),
                            Color.White.copy(alpha = 0.75f),
                            Color.White.copy(alpha = 0.15f),
                            Color.Transparent,
                        ),
                        start = Offset(x - band / 2f, 0f),
                        end = Offset(x + band / 2f, size.height),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_app_logo),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Deprecated("Use ShiningSproutLogo", ReplaceWith("ShiningSproutLogo(modifier)"))
@Composable
fun ShiningLifePlusLogo(modifier: Modifier = Modifier) = ShiningSproutLogo(modifier)
