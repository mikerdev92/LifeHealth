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
    val track: Color,
    val positive: Color,
    val onSun: Color,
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
    glass = Color(0xC8FFFFFF),
    glassBorder = Color(0x99E0B060),
    shadow = Color(0x00000000),
    track = Color(0x263A261C),
    positive = Color(0xFF2F7D55),
    onSun = Color(0xFF3A261C),
)

val SunsetDark = LifePlusColors(
    skyTop = Color(0xFF241612),
    skyMid = Color(0xFFC4784E),
    skyBottom = Color(0xFF120E0C),
    sun = Color(0xFFFFC56A),
    sunGlow = Color(0x66FFC56A),
    ridge = Color(0xFF4A2C26),
    ink = Color(0xFFFFF8F2),
    muted = Color(0xFFE7D5C8),
    glass = Color(0xC7241814),
    glassBorder = Color(0x66F0D0A0),
    shadow = Color(0x80000000),
    track = Color(0x33FFFFFF),
    positive = Color(0xFF8ED4A8),
    onSun = Color(0xFF3A261C),
)

fun itemColor(key: String): Color = when (key) {
    "water" -> Color(0xFF3AA0FF)
    "coffee" -> Color(0xFFE8892E)
    "cigarettes" -> Color(0xFFE8A03A)
    "steps" -> Color(0xFF8ED44A)
    "sleep" -> Color(0xFF9B7CFF)
    "reading" -> Color(0xFF6E96FF)
    "teal" -> Color(0xFF4ECDC4)
    "pink" -> Color(0xFFF0A0C4)
    "coral" -> Color(0xFFE87860)
    else -> Color(0xFFE8892E)
}

fun itemGradient(key: String): List<Color> = when (key) {
    "water" -> listOf(Color(0xFF7ED0FF), Color(0xFF1F78E8))
    "coffee" -> listOf(Color(0xFFFFC56A), Color(0xFFE07018))
    "cigarettes" -> listOf(Color(0xFFFFD27A), Color(0xFFE08820))
    "steps" -> listOf(Color(0xFFD8F56A), Color(0xFF62B828))
    "sleep" -> listOf(Color(0xFFD0C0FF), Color(0xFF6E4EE0))
    "reading" -> listOf(Color(0xFFB8D4FF), Color(0xFF3E6FE0))
    "coral" -> listOf(Color(0xFFFFC2A4), Color(0xFFE06048))
    else -> listOf(Color(0xFFFFD08A), Color(0xFFE08828))
}

val LocalLifePlusColors = staticCompositionLocalOf { SunsetDark }
