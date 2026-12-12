package com.health.lifeplus.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.health.lifeplus.data.preferences.AmbientEffect
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.data.preferences.ThemeMode

val LocalAppEnvironment = staticCompositionLocalOf { AppEnvironment.LIGHT }

/** The living background effect to draw (already resolved from AUTO). */
val LocalAmbientEffect = staticCompositionLocalOf { AmbientEffect.SHINE }

/** Glass and animation level (Settings › Appearance); read by glass, motion and the living background. */
val LocalEffectsLevel = staticCompositionLocalOf { com.health.lifeplus.domain.EffectsLevel.HIGH }

/** The profile's own choice (may be AUTO), e.g. for the widget preview's own scene. */
val LocalAmbientChoice = staticCompositionLocalOf { AmbientEffect.AUTO }

@Composable
@Suppress("UNUSED_PARAMETER")
fun LifePlusTheme(
    palette: LifePalette = LifePalette.SUNSET,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    environment: AppEnvironment = AppEnvironment.LIGHT,
    ambientEffect: AmbientEffect = AmbientEffect.AUTO,
    effects: com.health.lifeplus.domain.EffectsLevel = com.health.lifeplus.domain.EffectsLevel.HIGH,
    content: @Composable () -> Unit,
) {
    // Appearance owns light/dark so system dark mode cannot force light ink
    // onto bright seasonal backgrounds (unreadable titles/back/subtitles).
    val dark = environment.usesDarkTheme
    val colors = resolveLifePlusColors(environment.palette, dark)
    CompositionLocalProvider(
        LocalLifePlusColors provides colors,
        LocalAppEnvironment provides environment,
        LocalAmbientEffect provides ambientEffect.resolve(environment),
        LocalAmbientChoice provides ambientEffect,
        LocalEffectsLevel provides effects,
    ) {
        content()
    }
}