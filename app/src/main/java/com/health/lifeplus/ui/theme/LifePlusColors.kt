package com.health.lifeplus.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class LifePlusColors(
    val skyTop: Color,
    val skyMid: Color,
    val skyBottom: Color,
    val sun: Color,
    val sunGlow: Color,
    val ridge: Color,
    val ink: Color,
    val muted: Color,
    val glass: Color,
    val glassBorder: Color,
    val shadow: Color,
)

val SunsetLight = LifePlusColors(
    skyTop = Color(0xFFFFF6EC),
    skyMid = Color(0xFFF6D3B4),
    skyBottom = Color(0xFFE7B48A),
    sun = Color(0xFFF2B35A),
    sunGlow = Color(0x59F2B35A),
    ridge = Color(0xFFC4846A),
    ink = Color(0xFF3A261C),
    muted = Color(0xFF6E5146),
    glass = Color(0xD9FFFFFF),
    glassBorder = Color(0x80C9954A),
    shadow = Color(0x33A15C32),
)

val LocalLifePlusColors = staticCompositionLocalOf { SunsetLight }
