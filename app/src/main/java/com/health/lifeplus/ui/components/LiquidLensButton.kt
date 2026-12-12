package com.health.lifeplus.ui.components

import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import kotlin.math.min

/**
 * Lens shader ported from QWEA0/Liquid-Glass-Android (GlassLensRenderer, "Liquid Glass 2.0",
 * MIT License, Copyright (c) 2025-2026 pandadog), reduced to one shape.
 *
 * One AGSL pass over the blurred backdrop: a live rounded-rect SDF gives the glass a bevel;
 * along it the backdrop is refracted inward into a compressed mirror ring at the rim, the
 * R / G / B channels bend by different amounts (spectral fringes at the edge), saturation
 * follows a vibrancy curve, and two symmetric specular hairlines light the rim from the
 * top-left and bottom-right. While pressed, refraction grows 60%, the highlight eases 35%,
 * and the glass bulges under the finger.
 */
private const val LENS_AGSL = """
    uniform shader content;
    uniform float  margin;
    uniform float2 viewSize;
    uniform float4 shape1;
    uniform float4 radii1;
    uniform float  bevel;
    uniform float  refractPx;
    uniform float  falloff;
    uniform float2 sampleLo;
    uniform float2 sampleHi;
    uniform float  dispersion;
    uniform float2 lightDir;
    uniform float  specStrength;
    uniform float  rimBandMax;
    uniform float4 tintColor;
    uniform float4 glassTint;
    uniform float  satFactor;
    uniform float  press;
    uniform float2 touchPos;
    uniform float  touchAmp;

    // Corner radii r = (top-left, top-right, bottom-right, bottom-left).
    float sdRoundedBox4(float2 p, float2 b, float4 r) {
        float rx = (p.x > 0.0) ? ((p.y > 0.0) ? r.z : r.y) : ((p.y > 0.0) ? r.w : r.x);
        float2 q = abs(p) - b + rx;
        return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - rx;
    }

    float lensSDF(float2 p) {
        return sdRoundedBox4(p - shape1.xy, shape1.zw, radii1);
    }

    half4 main(float2 coord) {
        float2 p = coord - float2(margin, margin);
        if (p.x < 0.0 || p.y < 0.0 || p.x > viewSize.x || p.y > viewSize.y) {
            return half4(0.0);
        }
        float d = lensSDF(p);
        float cov = clamp(0.5 - d / 1.5, 0.0, 1.0);
        if (cov <= 0.004) {
            return half4(0.0);
        }

        // Outward normal from the SDF gradient.
        float2 n = float2(
            lensSDF(p + float2(1.0, 0.0)) - lensSDF(p - float2(1.0, 0.0)),
            lensSDF(p + float2(0.0, 1.0)) - lensSDF(p - float2(0.0, 1.0))
        );
        float nLen = length(n);
        n = nLen > 0.0001 ? n / nLen : float2(0.0, -1.0);

        // Bevel profile: inverse-power falloff, steepest right at the rim.
        float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
        float gB = pow(5.0, -falloff);
        float slope = (pow(1.0 + 4.0 * t, -falloff) - gB) / (1.0 - gB);

        // Inward refraction: the rim shows a compressed mirror of what is just inside.
        float refr = refractPx * (1.0 + 0.6 * press);
        float2 offset = n * (-slope * refr);

        // Liquid bulge under the finger while pressed.
        if (touchAmp > 0.001) {
            float2 tp = p - touchPos;
            float tr = length(tp);
            float sigma = max(max(shape1.z, shape1.w), 1.0);
            float bump = touchAmp * exp(-(tr * tr) / (sigma * sigma * 0.30));
            if (tr > 1.0) {
                offset -= (tp / tr) * (bump * refr * 0.5);
            }
        }

        // Dispersion: blue bends most, so the edge fringes into a spectrum.
        float2 cR = clamp(coord + offset * (1.0 - dispersion * slope), sampleLo, sampleHi);
        float2 cG = clamp(coord + offset, sampleLo, sampleHi);
        float2 cB = clamp(coord + offset * (1.0 + dispersion * slope), sampleLo, sampleHi);
        float3 col = float3(content.eval(cR).r, content.eval(cG).g, content.eval(cB).b);

        // Vibrancy: lift dull colors more than strong ones, protect highlights.
        float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
        float satNow = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
        float room = 1.0 - smoothstep(0.2, 0.85, satNow);
        float hl = 1.0 - smoothstep(0.75, 0.98, lum);
        float amount = 1.0 + (satFactor - 1.0) * mix(0.3, 1.0, room * hl);
        col = clamp(mix(float3(lum), col, amount), float3(0.0), float3(1.0));

        // Material tint (keeps the label readable), then a tinted medium for colored glass.
        col = mix(col, tintColor.rgb, tintColor.a);
        if (glassTint.a > 0.002) {
            float lumTint = dot(col, float3(0.2126, 0.7152, 0.0722));
            float3 absorbed = col * mix(float3(1.0), glassTint.rgb, 0.85);
            float3 scattered = glassTint.rgb * (0.38 * (1.0 - lumTint));
            col = mix(col, clamp(absorbed + scattered, float3(0.0), float3(1.0)), glassTint.a);
        }

        // Specular: two symmetric lobes of dot(N, -L) light a 2 px rim hairline; the lit
        // side adds a short inner glow. No constant outline.
        float facing = dot(n, -lightDir);
        float lobeF = pow(max(facing, 0.0), 4.5);
        float lobeB = pow(max(-facing, 0.0), 4.5);
        float bandW = clamp(bevel * 0.3, 2.0, rimBandMax);
        float glowIn = clamp((-d - 1.0) / 2.0, 0.0, 1.0);
        float glow = glowIn * pow(clamp(1.0 - (-d - 3.0) / bandW, 0.0, 1.0), 1.5) * cov;
        float hair = clamp(1.0 - abs(d + 1.0) / 2.0, 0.0, 1.0) * cov;
        float spec = (hair * 0.70 * (lobeF + lobeB) + glow * 0.10 * lobeF)
                     * specStrength * (1.0 - 0.35 * press);
        col += float3(spec);

        col = clamp(col, float3(0.0), float3(1.0));
        return half4(half3(col * cov), half(cov));
    }
"""

private val lensSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Liquid glass for buttons: the lens of QWEA0/Liquid-Glass-Android on Android 13+
 * (refraction ring, dispersion fringe, rim highlights, press bulge). Older versions, other
 * windows (dialogs) and non-rounded shapes fall back to [liquidGlass]. [press] adds the
 * elastic lean and the touch bulge; [accent] tints the glass (primary buttons).
 * Children are clipped to [shape].
 */
@Composable
fun Modifier.liquidButton(
    shape: Shape,
    accent: Color? = null,
    press: LiquidPress? = null,
): Modifier {
    if (com.health.lifeplus.ui.theme.LocalEffectsLevel.current == com.health.lifeplus.domain.EffectsLevel.LOW) {
        return liquidGlass(shape, accent = accent)
    }
    val colors = LocalLifePlusColors.current
    val dark = colors.ink.red + colors.ink.green + colors.ink.blue > 2.1f
    val layer = LocalGlassLayer.current
    val view = LocalView.current
    val live = layer.hostView != null && layer.hostView === view
    val pressLayer = if (press != null) {
        Modifier.graphicsLayer { press.applyLayer(this) }.then(press.input)
    } else {
        Modifier
    }
    val corners = shape as? CornerBasedShape
    // The lens shader runs per frame on every button: High effects only.
    val lensLevel = com.health.lifeplus.ui.theme.LocalEffectsLevel.current == com.health.lifeplus.domain.EffectsLevel.HIGH
    if (!lensSupported || !live || corners == null || !lensLevel) {
        return this
            .then(pressLayer)
            .liquidGlass(shape, accent = accent)
            .then(if (press != null) Modifier.drawBehind { press.drawHighlight(this) } else Modifier)
    }
    // Readability base: a light veil on light themes, a deep one on dark themes
    // (the repo's Regular material uses white at 14%).
    val tint = if (dark) floatArrayOf(0.06f, 0.04f, 0.10f, 0.20f) else floatArrayOf(1f, 1f, 1f, 0.16f)
    val glass = accent?.let { floatArrayOf(it.red, it.green, it.blue, 0.46f) } ?: floatArrayOf(0f, 0f, 0f, 0f)
    return this
        .then(pressLayer)
        .drawBackdrop(
            backdrop = layer.backdrop,
            shape = { shape },
            effects = {
                blur(if (dark) 2.dp.toPx() else 3.dp.toPx())
                val fx = this
                runtimeShaderEffect("LifePlusLiquidLens", LENS_AGSL, "content") {
                    val w = size.width
                    val h = size.height
                    val minDim = min(w, h)
                    val maxR = minDim / 2f
                    val tl = corners.topStart.toPx(size, fx).coerceAtMost(maxR)
                    val tr = corners.topEnd.toPx(size, fx).coerceAtMost(maxR)
                    val br = corners.bottomEnd.toPx(size, fx).coerceAtMost(maxR)
                    val bl = corners.bottomStart.toPx(size, fx).coerceAtMost(maxR)
                    // Size-adaptive lens (repo: adaptiveLensScale) so small buttons are not all rim.
                    val ref = 110.dp.toPx()
                    val bevel = min(20.dp.toPx(), minDim * 0.34f).coerceAtLeast(2f)
                    val refract = min(54.dp.toPx(), 0.7f * minDim * min(1f, minDim / ref))
                    val rimBand = min(2.dp.toPx(), minDim * 0.05f).coerceAtLeast(2f)
                    val pad = padding
                    val pressed = press?.progress ?: 0f
                    val touch = press?.touch
                    setFloatUniform("margin", pad)
                    setFloatUniform("viewSize", w, h)
                    setFloatUniform("shape1", w / 2f, h / 2f, w / 2f, h / 2f)
                    setFloatUniform("radii1", tl, tr, br, bl)
                    setFloatUniform("bevel", bevel)
                    setFloatUniform("refractPx", refract)
                    setFloatUniform("falloff", 2f)
                    setFloatUniform("sampleLo", 0f, 0f)
                    setFloatUniform("sampleHi", w + pad * 2f - 1f, h + pad * 2f - 1f)
                    setFloatUniform("dispersion", 0.22f)
                    setFloatUniform("lightDir", 0.866f, 0.5f)
                    setFloatUniform("specStrength", 1f)
                    setFloatUniform("rimBandMax", rimBand)
                    setFloatUniform("tintColor", tint)
                    setFloatUniform("glassTint", glass)
                    setFloatUniform("satFactor", 1.4f)
                    setFloatUniform("press", pressed)
                    setFloatUniform(
                        "touchPos",
                        (touch?.x ?: (w / 2f)).coerceIn(0f, w),
                        (touch?.y ?: (h / 2f)).coerceIn(0f, h),
                    )
                    setFloatUniform("touchAmp", pressed)
                }
            },
            highlight = null,
            shadow = null,
        )
        .clip(shape)
}
