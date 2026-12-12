package com.health.lifeplus.widget

import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AmbientEffect

/**
 * Native widget pieces, shared by every widget size.
 *
 * Effects: each is an indeterminate ProgressBar whose drawable is driven by level
 * (rotate / scale), so the launcher animates it at display frame rate with no app
 * redraws, alarms or wake-ups. Progress rings and bars are determinate ProgressBars
 * and text is native TextViews: rows carry no bitmaps, which keeps a scrolling list
 * small enough for the launcher. The Widget Designer preview draws the same shapes
 * with the same timings in Compose.
 *
 * Launchers pause these animations while the Home screen is hidden and when the system
 * "remove animations" setting is on (reduced motion is respected automatically).
 * Per-habit tint needs Android 12+; older versions show the warm default color.
 */
object WidgetFx {
    /** One pass of the light along a ring's filled arc (plus a short rest). */
    const val GLINT_MS = WidgetRingShine.CYCLE_MS

    /** One breath (grow + shrink) of the icon halo. Matches indeterminateDuration × 2 for "cycle". */
    const val HALO_MS = 1_600

    /** One sweep of the bar sheen. */
    const val SHEEN_MS = 2_600

    /** Smallest halo size during a breath (scale drawable 35% → 65% of full). */
    const val HALO_MIN_SCALE = 0.65f

    /** Burning step buttons (layout widget_fire_button). "Cycle" durations are one direction. */
    const val FIRE_SWEEP_MS = 3_200
    const val FIRE_HOT_MS = 2_300
    const val FIRE_GLOW_MS = 1_400
    const val FIRE_CORE_MS = 900

    /** Fire disk diameter as a fraction of the button box; the glow fills the rest. */
    const val FIRE_DISK = 0.80f

    /** Smallest glow (hidden behind the disk) and core sizes during a pulse. */
    const val FIRE_GLOW_MIN = 0.75f
    const val FIRE_CORE_MIN = 0.55f

    /** + / − button that looks on fire; the click is set on the Glance box around it. */
    fun fireButton(context: Context, plus: Boolean, motion: Boolean = true): RemoteViews =
        RemoteViews(
            context.packageName,
            // Low / Medium: the same fire, painted still (no launcher animations).
            if (motion) R.layout.widget_fire_button else R.layout.widget_fire_button_still,
        ).apply {
            setImageViewResource(
                R.id.widget_fire_glyph,
                if (plus) R.drawable.widget_fire_glyph_plus else R.drawable.widget_fire_glyph_minus,
            )
            setContentDescription(R.id.widget_fire_glyph, if (plus) "+" else "−")
        }

    /**
     * Living background (snow, rain, shine, wind, petals + drifting glow) for the widget:
     * one animated vector that the launcher runs on its render thread. [wide] picks the
     * 2:1 version for the 4×2 layout so particles stay round. Null when the effect is off.
     */
    fun atmosphere(context: Context, effect: AmbientEffect, wide: Boolean): RemoteViews? =
        atmosphereLayout(effect, wide)?.let { RemoteViews(context.packageName, it) }

    /** Layout for [atmosphere]; the designer preview inflates the very same one. */
    fun atmosphereLayout(effect: AmbientEffect, wide: Boolean): Int? = when (effect) {
        AmbientEffect.SNOW -> if (wide) R.layout.widget_atmos_snow_wide else R.layout.widget_atmos_snow
        AmbientEffect.RAIN -> if (wide) R.layout.widget_atmos_rain_wide else R.layout.widget_atmos_rain
        AmbientEffect.SHINE -> if (wide) R.layout.widget_atmos_shine_wide else R.layout.widget_atmos_shine
        AmbientEffect.WIND -> if (wide) R.layout.widget_atmos_wind_wide else R.layout.widget_atmos_wind
        AmbientEffect.PETALS -> if (wide) R.layout.widget_atmos_petals_wide else R.layout.widget_atmos_petals
        AmbientEffect.AUTO, AmbientEffect.OFF -> null
    }

    private const val MAX_PROGRESS = 1_000

    private val tintSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun sheen(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_fx_sheen)

    /** Icon halo, tinted to the habit color where RemoteViews allows it (Android 12+). */
    fun halo(context: Context, tint: Int): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_fx_halo).apply {
            if (tintSupported) {
                setColorStateList(R.id.widget_fx_halo, "setIndeterminateTintList", ColorStateList.valueOf(tint))
            }
        }

    /** Habit ring with optional centered percent label and orbiting glint. */
    fun ring(
        context: Context,
        fraction: Float,
        tint: Int,
        label: String?,
        labelColor: Int,
        labelSp: Float = 11f,
        shineFraction: Float = fraction,
        motion: Boolean = true,
    ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_ring).apply {
        setProgressBar(R.id.widget_ring_progress, MAX_PROGRESS, progressOf(fraction), false)
        if (tintSupported) {
            setColorStateList(R.id.widget_ring_progress, "setProgressTintList", ColorStateList.valueOf(tint))
        }
        shine(context, R.id.widget_ring_glint, WidgetRingShine.RING, shineFraction, motion)
        if (label == null) {
            setViewVisibility(R.id.widget_ring_label, View.GONE)
        } else {
            setTextViewText(R.id.widget_ring_label, label)
            setTextColor(R.id.widget_ring_label, labelColor)
            setTextViewTextSize(R.id.widget_ring_label, TypedValue.COMPLEX_UNIT_SP, labelSp)
        }
    }

    /** 2×2 tile ring with the habit icon centered inside it (resource icon, or a small bitmap). */
    fun tileRing(
        context: Context,
        fraction: Float,
        tint: Int,
        iconRes: Int?,
        iconBitmap: android.graphics.Bitmap?,
        sizeDp: Float,
        shineFraction: Float = fraction,
        motion: Boolean = true,
    ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_tile_ring).apply {
        setProgressBar(R.id.widget_tile_progress, MAX_PROGRESS, progressOf(fraction), false)
        if (tintSupported) {
            setColorStateList(R.id.widget_tile_progress, "setProgressTintList", ColorStateList.valueOf(tint))
        }
        shine(context, R.id.widget_tile_glint, WidgetRingShine.TILE, shineFraction, motion)
        when {
            iconRes != null -> setImageViewResource(R.id.widget_tile_icon, iconRes)
            iconBitmap != null -> setImageViewBitmap(R.id.widget_tile_icon, iconBitmap)
            else -> setImageViewResource(R.id.widget_tile_icon, R.drawable.ic_widget_logo)
        }
        val inset = (sizeDp * TILE_ICON_INSET * context.resources.displayMetrics.density).toInt()
        setViewPadding(R.id.widget_tile_icon, inset, inset, inset, inset)
    }

    /** Icon inset inside the tile ring, as a fraction of the ring size (fits within the hole). */
    const val TILE_ICON_INSET = 0.18f

    fun bar(context: Context, fraction: Float, tint: Int): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_bar).apply {
            setProgressBar(R.id.widget_bar_progress, MAX_PROGRESS, progressOf(fraction), false)
            if (tintSupported) {
                setColorStateList(R.id.widget_bar_progress, "setProgressTintList", ColorStateList.valueOf(tint))
            }
        }

    fun rowText(
        context: Context,
        title: String,
        value: String,
        titleColor: Int,
        valueColor: Int,
        titleSp: Float,
        valueSp: Float,
    ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_row_text).apply {
        setTextViewText(R.id.widget_row_title, title)
        setTextViewText(R.id.widget_row_value, value)
        setTextColor(R.id.widget_row_title, titleColor)
        setTextColor(R.id.widget_row_value, valueColor)
        setTextViewTextSize(R.id.widget_row_title, TypedValue.COMPLEX_UNIT_SP, titleSp)
        setTextViewTextSize(R.id.widget_row_value, TypedValue.COMPLEX_UNIT_SP, valueSp)
    }

    /** 4×2 "Today's progress" ring; label sizes scale with the ring so they always fit. */
    fun summaryRing(
        context: Context,
        summary: WidgetGoalSummary,
        diameterDp: Float,
        ink: Int,
        muted: Int,
        motion: Boolean = true,
    ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_summary_ring).apply {
        setProgressBar(R.id.widget_summary_progress, MAX_PROGRESS, progressOf(summary.percent / 100f), false)
        shine(context, R.id.widget_summary_glint, WidgetRingShine.SUMMARY, summary.percent / 100f, motion)
        val scale = (diameterDp / 120f).coerceIn(0.55f, 1.4f)
        setTextViewText(R.id.widget_summary_caption, com.health.lifeplus.data.text.AppText.string(context, R.string.widget_today_progress))
        setTextViewText(
            R.id.widget_summary_percent,
            if (summary.totalCount == 0) "—" else "${summary.percent}%",
        )
        setTextViewText(
            R.id.widget_summary_count,
            com.health.lifeplus.data.text.AppText.string(context, R.string.widget_goals_count, summary.metCount, summary.totalCount),
        )
        setTextColor(R.id.widget_summary_caption, muted)
        setTextColor(R.id.widget_summary_percent, ink)
        setTextColor(R.id.widget_summary_count, muted)
        setTextViewTextSize(R.id.widget_summary_caption, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
        setTextViewTextSize(R.id.widget_summary_percent, TypedValue.COMPLEX_UNIT_SP, 24f * scale)
        setTextViewTextSize(R.id.widget_summary_count, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    }

    /**
     * Puts the light that travels only along the filled arc into [containerId].
     * On Android 12+ the light is a stable view keyed by its layout: when the widget is
     * re-sent and this ring's fill step is unchanged, the launcher reuses the running view,
     * so its light keeps going instead of restarting. Only a ring whose step changed restarts.
     */
    private fun RemoteViews.shine(
        context: Context,
        containerId: Int,
        layouts: IntArray,
        fraction: Float,
        motion: Boolean = true,
    ) {
        removeAllViews(containerId)
        // The travelling light is a looping effect: High only.
        val layout = if (motion) WidgetRingShine.layoutFor(layouts, fraction) else null
        if (layout == null) {
            setViewVisibility(containerId, View.GONE)
        } else {
            setViewVisibility(containerId, View.VISIBLE)
            val light = RemoteViews(context.packageName, layout)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                addStableView(containerId, light, layout)
            } else {
                addView(containerId, light)
            }
        }
    }

    private fun progressOf(fraction: Float): Int =
        (fraction.coerceIn(0f, 1f) * MAX_PROGRESS).toInt()
}
