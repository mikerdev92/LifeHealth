package com.health.lifeplus.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun LifePlusTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLifePlusColors provides SunsetLight) {
        content()
    }
}
