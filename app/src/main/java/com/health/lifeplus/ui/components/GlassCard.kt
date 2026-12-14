package com.health.lifeplus.ui.components

import android.os.Build
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.ui.theme.LocalAppEnvironment
import com.health.lifeplus.ui.theme.LocalEffectsLevel
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import kotlin.math.min

/**
 * Liquid glass (Kyant0/AndroidLiquidGlass "backdrop"): every panel blurs, saturates and
 * refracts what is behind it, with the library's edge highlight. There is no other panel
 * styling (no gradients, rims, borders or elevation shadows).
 *
 * What a panel sees is the nearest [GlassBackdropHost] above it. Panels in another window
 * (dialogs) or with no host draw only their tint, made thicker so text stays readable.
 * Blur and vibrancy need Android 12+, refraction Android 13+; older versions use the
 * thicker tint as well.
 */
@Immutable
class GlassLayer internal constructor(val backdrop: Backdrop, internal val hostView: View?)

val LocalGlassLayer = staticCompositionLocalOf { GlassLayer(emptyBackdrop(), null) }

/**
 * Draws [background] into a backdrop layer and lets every glass panel in [content]
 * refract it. Glass panels must not be inside [background] (that would draw the layer
 * into itself).
 */
@Composable
fun GlassBackdropHost(
    modifier: Modifier = Modifier,
    background: @Composable (Modifier) -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val view = LocalView.current
    // Low effects: nothing refracts, so the background is not captured into a layer at all.
    val capture = LocalEffectsLevel.current != EffectsLevel.LOW
    val layer = remember(backdrop, view, capture) { GlassLayer(backdrop, view.takeIf { capture }) }
    Box(modifier) {
        background(Modifier.fillMaxSize().captureBackdrop(backdrop))
        CompositionLocalProvider(LocalGlassLayer provides layer) {
            content()
        }
    }
}

/** [layerBackdrop] unless effects are Low (then glass is tint only and needs no capture). */
@Composable
fun Modifier.captureBackdrop(backdrop: com.kyant.backdrop.backdrops.LayerBackdrop): Modifier =
    if (LocalEffectsLevel.current == EffectsLevel.LOW) this else layerBackdrop(backdrop)

/** Provides [backdrop] (e.g. one that also holds a screen's content) to overlays in [content]. */
@Composable
fun ProvideGlassBackdrop(backdrop: Backdrop, content: @Composable () -> Unit) {
    val view = LocalView.current
    val capture = LocalEffectsLevel.current != EffectsLevel.LOW
    val layer = remember(backdrop, view, capture) { GlassLayer(backdrop, view.takeIf { capture }) }
    CompositionLocalProvider(LocalGlassLayer provides layer, content = content)
}

private val renderEffects = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** How much of the wash color shows through a panel: the environment's, or a part's own. */
private const val ENVIRONMENT_WASH = 0.20f
private const val PART_WASH = 0.30f

/**
 * Share of the color in a flat, nearly opaque fill (Low, and glass that cannot blur).
 * Nothing shows through it, so the color has to live in the fill itself.
 */
private const val ENVIRONMENT_FLAT_MIX = 0.32f
private const val PART_FLAT_MIX = 0.45f

/** A flat fill at [alpha] holding a clear share of [wash], softer on dark themes. */
private fun flatFill(dark: Boolean, wash: Color, part: Boolean, alpha: Float): Color {
    val base = if (dark) Color(0xFF14101F) else Color.White
    val mix = (if (part) PART_FLAT_MIX else ENVIRONMENT_FLAT_MIX) * (if (dark) 0.7f else 1f)
    return androidx.compose.ui.graphics.lerp(base, wash, mix).copy(alpha = alpha)
}

/**
 * The panel fill: white (or night purple on dark themes) washed with [wash] so that, at
 * [alpha], about [strength] of the color shows whatever the glass level. Thin live glass
 * needs a stronger mix than the dense flat fill to look the same.
 */
private fun washedFill(dark: Boolean, wash: Color, strength: Float, alpha: Float): Color {
    val base = if (dark) Color(0xFF14101F) else Color.White
    val mix = (strength / alpha).coerceAtMost(if (dark) 0.5f else 0.8f)
    return androidx.compose.ui.graphics.lerp(base, wash, mix).copy(alpha = alpha)
}

/**
 * Liquid glass surface in [shape]. Children are clipped to the shape.
 * [strong] is for popups and sheets that sit over busy content: a denser tint.
 * [accent] colors the glass (primary buttons).
 * [partColor] gives a part its own soft color (e.g. a habit card); otherwise the panel
 * takes a soft wash of the current environment's color instead of plain white.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    strong: Boolean = false,
    accent: Color? = null,
    partColor: Color? = null,
): Modifier {
    val colors = LocalLifePlusColors.current
    val dark = colors.ink.red + colors.ink.green + colors.ink.blue > 2.1f
    val wash = partColor ?: environmentTint(LocalAppEnvironment.current)
    val strength = if (partColor != null) PART_WASH else ENVIRONMENT_WASH
    if (LocalEffectsLevel.current == EffectsLevel.LOW) {
        // Low effects: one clipped fill, no backdrop node or graphics layer.
        val flat = flatFill(dark, wash, partColor != null, if (dark) 0.86f else 0.80f)
        val fill = if (accent != null) androidx.compose.ui.graphics.lerp(flat, accent.copy(alpha = 1f), 0.70f) else flat
        return this.background(fill, shape).clip(shape)
    }
    val layer = LocalGlassLayer.current
    val view = LocalView.current
    // A layer from another window (dialogs) cannot be placed correctly: use tint only.
    val live = renderEffects && layer.hostView != null && layer.hostView === view
    val backdrop = if (live) layer.backdrop else emptyBackdrop()
    val tintAlpha = when {
        !live -> if (dark) 0.86f else 0.80f
        strong -> if (dark) 0.52f else 0.46f
        else -> if (dark) 0.30f else 0.24f
    }
    val tint = if (live) washedFill(dark, wash, strength, tintAlpha) else flatFill(dark, wash, partColor != null, tintAlpha)
    // Lens refraction only on High; Medium keeps the frosted blur.
    val refracts = shape is CornerBasedShape && LocalEffectsLevel.current == EffectsLevel.HIGH
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(if (strong) 14.dp.toPx() else 8.dp.toPx())
                if (refracts) {
                    // lens() needs height <= smallest corner radius and amount <= min side.
                    val minSide = size.minDimension
                    val corners = shape
                    val minCorner = minOf(
                        corners.topStart.toPx(size, this),
                        corners.topEnd.toPx(size, this),
                        corners.bottomStart.toPx(size, this),
                        corners.bottomEnd.toPx(size, this),
                    ).coerceAtMost(minSide / 2f)
                    lens(
                        refractionHeight = min(min(14.dp.toPx(), minSide * 0.22f), minCorner),
                        refractionAmount = min(28.dp.toPx(), minSide * 0.5f),
                        depthEffect = true,
                    )
                }
            },
            highlight = { Highlight.Default },
            shadow = null,
            onDrawSurface = {
                drawRect(tint)
                // Colored glass (e.g. a primary button): the accent laid over the tint.
                if (accent != null) drawRect(accent.copy(alpha = if (live) 0.42f else 0.70f))
            },
        )
        .clip(shape)
}

/**
 * Rounded liquid glass panel (the shared card surface of every screen), softly colored
 * by the environment, or by [partColor] for a part with a color of its own.
 */
@Composable
fun Modifier.glassSurface(corner: Dp = 28.dp, partColor: Color? = null): Modifier =
    liquidGlass(RoundedCornerShape(corner), partColor = partColor)

/**
 * Classic frosted glassmorphism (no lens, no refraction) for panels that sit on a glass
 * card: a translucent milky fill, a soft sheen from the top, and a thin light rim that is
 * brightest at the top-left. [inset] is the deeper well used for inputs inside a panel.
 */
@Composable
fun Modifier.frostedGlass(shape: Shape, inset: Boolean = false): Modifier {
    val colors = LocalLifePlusColors.current
    val dark = colors.ink.red + colors.ink.green + colors.ink.blue > 2.1f
    val wash = environmentTint(LocalAppEnvironment.current)
    val alpha = when {
        dark && inset -> 0.08f
        dark -> 0.10f
        inset -> 0.30f
        else -> 0.22f
    }
    // Lightly colored by the environment, like the glass panels it sits on.
    val fill = androidx.compose.ui.graphics.lerp(Color.White, wash, if (dark) 0.35f else 0.25f).copy(alpha = alpha)
    val sheenTop = Color.White.copy(alpha = if (dark) 0.10f else if (inset) 0.10f else 0.26f)
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.38f else 0.85f),
            Color.White.copy(alpha = if (dark) 0.08f else 0.22f),
            Color.White.copy(alpha = if (dark) 0.20f else 0.55f),
        ),
    )
    return this
        .clip(shape)
        .background(fill, shape)
        .background(Brush.verticalGradient(listOf(sheenTop, Color.Transparent)), shape)
        .border(1.dp, rim, shape)
}
