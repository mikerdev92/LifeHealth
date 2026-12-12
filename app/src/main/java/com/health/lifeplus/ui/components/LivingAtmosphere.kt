package com.health.lifeplus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.withFrameNanos
import com.health.lifeplus.data.preferences.AmbientEffect
import com.health.lifeplus.ui.theme.LifePlusColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The "living" layer over the scenic background: a slowly flowing gradient glow plus
 * snow, rain, sparkles, wind or petals.
 *
 * Battery (§17): the clock is the display frame clock, which stops whenever the app is
 * not visible, and it is read only in the draw phase, so frames redraw this one canvas
 * without recomposing anything. Reduced motion (§2): nothing is drawn when the system
 * animation scale is 0.
 */
@Composable
fun LivingAtmosphere(effect: AmbientEffect, colors: LifePlusColors, dark: Boolean, modifier: Modifier = Modifier) {
    if (effect == AmbientEffect.OFF || effect == AmbientEffect.AUTO) return
    // Redraws the whole screen every frame: High effects only.
    if (!rememberAmbientMotion()) return
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> seconds.floatValue = (now - start) / 1_000_000_000f }
        }
    }
    val particles = remember(effect) { seedParticles(effect) }
    Canvas(modifier) {
        val t = seconds.floatValue
        drawFlowingGradient(t, colors, dark)
        when (effect) {
            AmbientEffect.SNOW -> drawSnow(t, particles)
            AmbientEffect.RAIN -> drawRain(t, particles, dark)
            AmbientEffect.SHINE -> drawShine(t, particles, colors)
            AmbientEffect.WIND -> drawWind(t, particles)
            AmbientEffect.PETALS -> drawPetals(t, particles)
            else -> Unit
        }
    }
}

/** Per-particle random constants (fractions; scaled to the screen while drawing). */
private class AmbientParticle(
    val x: Float,
    val y: Float,
    val size: Float,
    val speed: Float,
    val phase: Float,
    val sway: Float,
)

private fun seedParticles(effect: AmbientEffect): List<AmbientParticle> {
    val count = when (effect) {
        AmbientEffect.SNOW -> 60
        AmbientEffect.RAIN -> 70
        AmbientEffect.SHINE -> 28
        AmbientEffect.WIND -> 26
        AmbientEffect.PETALS -> 24
        else -> 0
    }
    val random = Random(effect.ordinal * 7919 + 17)
    return List(count) {
        AmbientParticle(
            x = random.nextFloat(),
            y = random.nextFloat(),
            size = random.nextFloat(),
            speed = random.nextFloat(),
            phase = random.nextFloat() * 2f * PI.toFloat(),
            sway = random.nextFloat(),
        )
    }
}

/** Positive modulo, so particles wrap around the screen smoothly. */
private fun wrap(value: Float, range: Float): Float = ((value % range) + range) % range

// ------------------------------------------------------------------ active gradient

/** Two soft color glows that drift and breathe across the sky. */
private fun DrawScope.drawFlowingGradient(t: Float, colors: LifePlusColors, dark: Boolean) {
    val w = size.width
    val h = size.height
    val a = if (dark) 0.22f else 0.16f
    val breathe = 0.8f + 0.2f * sin(t * 0.5f)
    val c1 = Offset(w * (0.5f + 0.38f * sin(t * 0.09f)), h * (0.22f + 0.12f * cos(t * 0.07f)))
    val c2 = Offset(w * (0.5f + 0.4f * cos(t * 0.06f + 1.3f)), h * (0.62f + 0.14f * sin(t * 0.08f + 0.6f)))
    drawCircle(
        Brush.radialGradient(
            listOf(colors.sun.copy(alpha = a * breathe), Color.Transparent),
            center = c1,
            radius = w * 0.75f,
        ),
        radius = w * 0.75f,
        center = c1,
    )
    drawCircle(
        Brush.radialGradient(
            listOf(colors.skyMid.copy(alpha = a * (1.8f - breathe)), Color.Transparent),
            center = c2,
            radius = w * 0.85f,
        ),
        radius = w * 0.85f,
        center = c2,
    )
}

// ------------------------------------------------------------------ snow

private fun DrawScope.drawSnow(t: Float, particles: List<AmbientParticle>) {
    val d = density
    val h = size.height + 20f * d
    particles.forEach { p ->
        val r = (1.4f + p.size * 3.2f) * d
        val fall = (18f + p.speed * 40f + p.size * 14f) * d
        val y = wrap(p.y * h + t * fall, h) - 10f * d
        val x = wrap(p.x * size.width + sin(t * (0.5f + p.sway) + p.phase) * (10f + p.sway * 16f) * d, size.width)
        val alpha = 0.45f + p.size * 0.45f
        drawCircle(Color.White.copy(alpha = alpha * 0.25f), radius = r * 2.2f, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = alpha), radius = r, center = Offset(x, y))
    }
}

// ------------------------------------------------------------------ rain

private fun DrawScope.drawRain(t: Float, particles: List<AmbientParticle>, dark: Boolean) {
    val d = density
    val h = size.height + 60f * d
    val tint = if (dark) Color(0xFFBFD8FF) else Color(0xFFE8F2FF)
    particles.forEach { p ->
        val len = (14f + p.size * 16f) * d
        val fall = (520f + p.speed * 380f) * d
        val y = wrap(p.y * h + t * fall, h) - 30f * d
        val drift = y * 0.18f
        val x = wrap(p.x * size.width + drift, size.width)
        drawLine(
            Brush.linearGradient(
                listOf(tint.copy(alpha = 0f), tint.copy(alpha = 0.28f + p.size * 0.3f)),
                start = Offset(x - len * 0.18f, y - len),
                end = Offset(x, y),
            ),
            start = Offset(x - len * 0.18f, y - len),
            end = Offset(x, y),
            strokeWidth = (1f + p.size * 0.9f) * d,
            cap = StrokeCap.Round,
        )
    }
}

// ------------------------------------------------------------------ shine

private fun DrawScope.drawShine(t: Float, particles: List<AmbientParticle>, colors: LifePlusColors) {
    val d = density
    // A soft beam of light sweeping across the sky every ~11 s.
    val sweep = wrap(t / 11f, 1f)
    val bandX = -size.width * 0.6f + sweep * size.width * 2.2f
    rotate(degrees = 18f, pivot = Offset(size.width / 2f, size.height / 2f)) {
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = 0.13f),
                1f to Color.Transparent,
                startX = bandX,
                endX = bandX + size.width * 0.5f,
            ),
            topLeft = Offset(-size.width, -size.height),
            size = Size(size.width * 3f, size.height * 3f),
        )
    }
    // Twinkling four-point sparkles that slowly float upward.
    val h = size.height
    particles.forEach { p ->
        val twinkle = sin(t * (1.2f + p.speed * 1.8f) + p.phase)
        val glow = (twinkle * twinkle).let { if (twinkle > 0f) it else it * 0.15f }
        if (glow < 0.04f) return@forEach
        val y = wrap(p.y * h - t * (4f + p.speed * 8f) * d, h)
        val x = p.x * size.width + sin(t * 0.3f + p.phase) * 6f * d
        val r = (5f + p.size * 9f) * d * (0.6f + 0.4f * glow)
        val color = if (p.sway > 0.5f) Color.White else colors.sun
        sparkle(Offset(x, y), r, color.copy(alpha = 0.85f * glow))
    }
}

private fun DrawScope.sparkle(center: Offset, r: Float, color: Color) {
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = color.alpha * 0.55f), Color.Transparent), center = center, radius = r),
        radius = r,
        center = center,
    )
    val thin = r * 0.16f
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + thin, center.y - thin)
        lineTo(center.x + r, center.y)
        lineTo(center.x + thin, center.y + thin)
        lineTo(center.x, center.y + r)
        lineTo(center.x - thin, center.y + thin)
        lineTo(center.x - r, center.y)
        lineTo(center.x - thin, center.y - thin)
        close()
    }
    drawPath(path, color)
}

// ------------------------------------------------------------------ wind

private fun DrawScope.drawWind(t: Float, particles: List<AmbientParticle>) {
    val d = density
    val span = size.width + 240f * d
    particles.forEachIndexed { i, p ->
        if (i % 3 == 0) {
            // Tumbling leaf.
            val x = wrap(p.x * span + t * (70f + p.speed * 90f) * d, span) - 60f * d
            val y = p.y * size.height + sin(t * (0.9f + p.sway) + p.phase) * 30f * d
            val leaf = (6f + p.size * 6f) * d
            val color = if (p.sway > 0.5f) Color(0xFFE8892E) else Color(0xFFF2C14E)
            translate(x, y) {
                rotate(degrees = t * (90f + p.speed * 160f) + p.phase * 57f, pivot = Offset.Zero) {
                    drawOval(
                        color.copy(alpha = 0.8f),
                        topLeft = Offset(-leaf, -leaf * 0.45f),
                        size = Size(leaf * 2f, leaf * 0.9f),
                    )
                }
            }
        } else {
            // Wind streak: a curved wisp that fades in and out as it travels.
            val length = (60f + p.size * 90f) * d
            val x = wrap(p.x * span + t * (160f + p.speed * 160f) * d, span) - 120f * d
            val y = p.y * size.height
            val life = sin(PI.toFloat() * wrap(p.x + t * 0.11f * (0.6f + p.speed), 1f))
            val path = Path().apply {
                moveTo(x, y)
                cubicTo(
                    x + length * 0.33f, y - 10f * d * sin(t + p.phase),
                    x + length * 0.66f, y + 10f * d * cos(t + p.phase),
                    x + length, y,
                )
            }
            drawPath(
                path,
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.35f * abs(life)), Color.Transparent),
                    startX = x,
                    endX = x + length,
                ),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = (1.2f + p.sway) * d, cap = StrokeCap.Round),
            )
        }
    }
}

// ------------------------------------------------------------------ petals

private fun DrawScope.drawPetals(t: Float, particles: List<AmbientParticle>) {
    val d = density
    val h = size.height + 30f * d
    particles.forEach { p ->
        val fall = (22f + p.speed * 30f) * d
        val y = wrap(p.y * h + t * fall, h) - 15f * d
        val x = wrap(p.x * size.width + t * 12f * d + sin(t * (0.7f + p.sway) + p.phase) * 24f * d, size.width)
        val petal = (5f + p.size * 5f) * d
        val color = if (p.sway > 0.45f) Color(0xFFFFB7C9) else Color(0xFFFFD6E0)
        translate(x, y) {
            rotate(degrees = sin(t * (1.1f + p.speed) + p.phase) * 70f + p.phase * 30f, pivot = Offset.Zero) {
                drawOval(
                    Brush.linearGradient(
                        listOf(color.copy(alpha = 0.92f), Color.White.copy(alpha = 0.75f)),
                        start = Offset(-petal, 0f),
                        end = Offset(petal, 0f),
                    ),
                    topLeft = Offset(-petal, -petal * 0.55f),
                    size = Size(petal * 2f, petal * 1.1f),
                )
            }
        }
    }
}
