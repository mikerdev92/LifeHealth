package com.health.lifeplus.widget

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * CPU version of the liquid glass button lens (ported from QWEA0/Liquid-Glass-Android,
 * GlassLensRenderer, MIT License, Copyright (c) 2025-2026 pandadog) for home widgets.
 *
 * Widgets are RemoteViews: no shaders and no live backdrop. So the lens is baked once into
 * the widget's static background picture: the whole widget becomes a glass slab whose
 * bevel refracts the scene into a compressed mirror ring along the edge, with per-channel
 * dispersion (spectral fringe), a vibrancy lift in the bevel and two symmetric specular
 * hairlines (top-left and bottom-right). Same maths as the in-app lens, per pixel, only
 * inside the bevel band. The result is cached with the background, so taps cost nothing.
 */
internal object WidgetGlassLens {

    /**
     * Applies the lens in place. Sizes are in bitmap pixels; [unit] is one dp in bitmap
     * pixels (density × downscale), used for hairline widths.
     */
    fun apply(bitmap: Bitmap, cornerPx: Float, unit: Float) {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 8 || h < 8) return
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        val out = src.copyOf()

        val minDim = min(w, h).toFloat()
        val halfW = w / 2f
        val halfH = h / 2f
        val radius = cornerPx.coerceIn(0f, minDim / 2f)
        // Size-adaptive lens, as in the repo (adaptiveLensScale) and the in-app buttons.
        val bevel = min(16f * unit, minDim * 0.3f).coerceAtLeast(2f)
        // Gentler than the buttons: a widget picture is busy, a deep fold turns into stripes.
        val refract = min(26f * unit, 0.5f * minDim * min(1f, minDim / (110f * unit)))
        val falloff = 2f
        val gB = 5f.pow(-falloff)
        val dispersion = 0.22f
        val satFactor = 1.4f
        val hairHalf = max(1f, 1.4f * unit)
        val rimBand = max(2f, min(2f * unit, minDim * 0.05f))
        // Light from the top-left (repo default axis ≈ 30° from horizontal).
        val lx = 0.866f
        val ly = 0.5f

        for (y in 0 until h) {
            val py = y + 0.5f
            for (x in 0 until w) {
                val px = x + 0.5f
                val d = sdf(px - halfW, py - halfH, halfW, halfH, radius)
                if (d > 0.75f || -d > bevel) continue
                val cov = (0.5f - d / 1.5f).coerceIn(0f, 1f)
                if (cov <= 0.004f) continue

                // Outward normal from the SDF gradient.
                var nx = sdf(px + 1f - halfW, py - halfH, halfW, halfH, radius) -
                    sdf(px - 1f - halfW, py - halfH, halfW, halfH, radius)
                var ny = sdf(px - halfW, py + 1f - halfH, halfW, halfH, radius) -
                    sdf(px - halfW, py - 1f - halfH, halfW, halfH, radius)
                val nl = sqrt(nx * nx + ny * ny)
                if (nl > 1e-4f) { nx /= nl; ny /= nl } else { nx = 0f; ny = -1f }

                val t = (-d / bevel).coerceIn(0f, 1f)
                val slope = ((1f + 4f * t).pow(-falloff) - gB) / (1f - gB)

                // Inward refraction with dispersion: blue bends most.
                val ox = nx * (-slope * refract)
                val oy = ny * (-slope * refract)
                val r = channel(src, w, h, px + ox * (1f - dispersion * slope), py + oy * (1f - dispersion * slope), 16)
                val g = channel(src, w, h, px + ox, py + oy, 8)
                val b = channel(src, w, h, px + ox * (1f + dispersion * slope), py + oy * (1f + dispersion * slope), 0)
                var cr = r / 255f
                var cg = g / 255f
                var cb = b / 255f

                // Vibrancy lift, fading out with the bevel so the interior keeps its colors.
                val lum = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb
                val satNow = max(cr, max(cg, cb)) - min(cr, min(cg, cb))
                val room = 1f - smooth(0.2f, 0.85f, satNow)
                val hl = 1f - smooth(0.75f, 0.98f, lum)
                val amount = 1f + (satFactor - 1f) * (0.3f + 0.7f * room * hl) * slope
                cr = (lum + (cr - lum) * amount).coerceIn(0f, 1f)
                cg = (lum + (cg - lum) * amount).coerceIn(0f, 1f)
                cb = (lum + (cb - lum) * amount).coerceIn(0f, 1f)

                // Specular: two symmetric lobes light a rim hairline; the lit side adds a
                // short inner glow. No constant outline.
                val facing = nx * -lx + ny * -ly
                val lobeF = max(facing, 0f).pow(4.5f)
                val lobeB = max(-facing, 0f).pow(4.5f)
                val glowIn = ((-d - hairHalf) / (2f * hairHalf)).coerceIn(0f, 1f)
                val glow = glowIn * (1f - (-d - 3f * hairHalf) / rimBand).coerceIn(0f, 1f).pow(1.5f)
                val hair = (1f - abs(d + hairHalf) / (2f * hairHalf)).coerceIn(0f, 1f)
                val spec = hair * 0.85f * (lobeF + lobeB) + glow * 0.16f * lobeF
                cr = (cr + spec).coerceIn(0f, 1f)
                cg = (cg + spec).coerceIn(0f, 1f)
                cb = (cb + spec).coerceIn(0f, 1f)

                // Blend the glass over the original by coverage (anti-aliased edge).
                val i = y * w + x
                val o = src[i]
                val fr = (cr * 255f * cov + ((o shr 16) and 0xFF) * (1f - cov)).toInt()
                val fg = (cg * 255f * cov + ((o shr 8) and 0xFF) * (1f - cov)).toInt()
                val fb = (cb * 255f * cov + (o and 0xFF) * (1f - cov)).toInt()
                out[i] = (0xFF shl 24) or (fr shl 16) or (fg shl 8) or fb
            }
        }
        bitmap.setPixels(out, 0, w, 0, 0, w, h)
    }

    private fun sdf(px: Float, py: Float, bx: Float, by: Float, r: Float): Float {
        val qx = abs(px) - bx + r
        val qy = abs(py) - by + r
        val ox = max(qx, 0f)
        val oy = max(qy, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
    }

    /** Bilinear sample of one 8-bit channel at (x, y), clamped to the bitmap. */
    private fun channel(src: IntArray, w: Int, h: Int, x: Float, y: Float, shift: Int): Float {
        val fx = (x - 0.5f).coerceIn(0f, w - 1f)
        val fy = (y - 0.5f).coerceIn(0f, h - 1f)
        val x0 = fx.toInt()
        val y0 = fy.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val ax = fx - x0
        val ay = fy - y0
        fun c(xx: Int, yy: Int) = ((src[yy * w + xx] shr shift) and 0xFF).toFloat()
        val top = c(x0, y0) + (c(x1, y0) - c(x0, y0)) * ax
        val bottom = c(x0, y1) + (c(x1, y1) - c(x0, y1)) * ax
        return top + (bottom - top) * ay
    }

    private fun smooth(e0: Float, e1: Float, v: Float): Float {
        val t = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
