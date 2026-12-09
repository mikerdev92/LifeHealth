package com.health.lifeplus.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.data.preferences.ThemeMode

val LocalAppEnvironment = staticCompositionLocalOf { AppEnvironment.LIGHT }

@Composable
fun LifePlusTheme(
    palette: LifePalette = LifePalette.SUNSET,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    environment: AppEnvironment = AppEnvironment.LIGHT,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = resolveLifePlusColors(palette, dark)
    CompositionLocalProvider(
        LocalLifePlusColors provides colors,
        LocalAppEnvironment provides environment,
    ) {
        content()
    }
}