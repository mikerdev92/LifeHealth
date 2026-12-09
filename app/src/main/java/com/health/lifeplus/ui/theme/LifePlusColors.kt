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

val TwilightLight = LifePlusColors(
    skyTop = Color(0xFFF0EEFF),
    skyMid = Color(0xFFC8B8E8),
    skyBottom = Color(0xFF9A88C8),
    sun = Color(0xFFB8A0FF),
    sunGlow = Color(0x59B8A0FF),
    ridge = Color(0xFF6A5898),
    ink = Color(0xFF241A3C),
    muted = Color(0xFF5C5080),
    glass = Color(0xC8FFFFFF),
    glassBorder = Color(0x99B8A0E8),
    shadow = Color(0x00000000),
    track = Color(0x26241A3C),
    positive = Color(0xFF4A9E7A),
    onSun = Color(0xFF241A3C),
)

val TwilightDark = LifePlusColors(
    skyTop = Color(0xFF141028),
    skyMid = Color(0xFF4A3880),
    skyBottom = Color(0xFF0A0818),
    sun = Color(0xFFC8B0FF),
    sunGlow = Color(0x66C8B0FF),
    ridge = Color(0xFF382E5C),
    ink = Color(0xFFF4F0FF),
    muted = Color(0xFFC8C0E0),
    glass = Color(0xC7141028),
    glassBorder = Color(0x66C8B0FF),
    shadow = Color(0x80000000),
    track = Color(0x33FFFFFF),
    positive = Color(0xFF9ED4B8),
    onSun = Color(0xFF241A3C),
)

val ForestLight = LifePlusColors(
    skyTop = Color(0xFFF2FAF0),
    skyMid = Color(0xFFB8D8B0),
    skyBottom = Color(0xFF88B880),
    sun = Color(0xFF98D070),
    sunGlow = Color(0x5998D070),
    ridge = Color(0xFF5A8850),
    ink = Color(0xFF1E3018),
    muted = Color(0xFF4A6044),
    glass = Color(0xC8FFFFFF),
    glassBorder = Color(0x9988C878),
    shadow = Color(0x00000000),
    track = Color(0x261E3018),
    positive = Color(0xFF2F7D55),
    onSun = Color(0xFF1E3018),
)

val ForestDark = LifePlusColors(
    skyTop = Color(0xFF101810),
    skyMid = Color(0xFF3A6838),
    skyBottom = Color(0xFF081008),
    sun = Color(0xFFB0E878),
    sunGlow = Color(0x66B0E878),
    ridge = Color(0xFF2A4428),
    ink = Color(0xFFF0F8EC),
    muted = Color(0xFFC0D8B8),
    glass = Color(0xC7101810),
    glassBorder = Color(0x6688C878),
    shadow = Color(0x80000000),
    track = Color(0x33FFFFFF),
    positive = Color(0xFF9ED4A8),
    onSun = Color(0xFF1E3018),
)

val OceanLight = LifePlusColors(
    skyTop = Color(0xFFE8F6FF),
    skyMid = Color(0xFFA8D4F0),
    skyBottom = Color(0xFF68A8D8),
    sun = Color(0xFF78C8FF),
    sunGlow = Color(0x5978C8FF),
    ridge = Color(0xFF4888B0),
    ink = Color(0xFF14283C),
    muted = Color(0xFF446878),
    glass = Color(0xC8FFFFFF),
    glassBorder = Color(0x9978C8FF),
    shadow = Color(0x00000000),
    track = Color(0x2614283C),
    positive = Color(0xFF2F7D88),
    onSun = Color(0xFF14283C),
)

val OceanDark = LifePlusColors(
    skyTop = Color(0xFF081820),
    skyMid = Color(0xFF286888),
    skyBottom = Color(0xFF040C14),
    sun = Color(0xFF88D8FF),
    sunGlow = Color(0x6688D8FF),
    ridge = Color(0xFF1E4058),
    ink = Color(0xFFE8F4FF),
    muted = Color(0xFFB0C8D8),
    glass = Color(0xC7081418),
    glassBorder = Color(0x6688D8FF),
    shadow = Color(0x80000000),
    track = Color(0x33FFFFFF),
    positive = Color(0xFF8ED4D0),
    onSun = Color(0xFF14283C),
)

val AuroraLight = LifePlusColors(
    skyTop = Color(0xFFE8FFF8),
    skyMid = Color(0xFFA8E8D8),
    skyBottom = Color(0xFFC8B0FF),
    sun = Color(0xFF70E8C8),
    sunGlow = Color(0x5970E8C8),
    ridge = Color(0xFF6898A0),
    ink = Color(0xFF1A2830),
    muted = Color(0xFF4A6070),
    glass = Color(0xC8FFFFFF),
    glassBorder = Color(0x9970E8C8),
    shadow = Color(0x00000000),
    track = Color(0x261A2830),
    positive = Color(0xFF3A9888),
    onSun = Color(0xFF1A2830),
)

val AuroraDark = LifePlusColors(
    skyTop = Color(0xFF081820),
    skyMid = Color(0xFF388878),
    skyBottom = Color(0xFF281848),
    sun = Color(0xFF88FFE8),
    sunGlow = Color(0x6688FFE8),
    ridge = Color(0xFF284848),
    ink = Color(0xFFE8FFF8),
    muted = Color(0xFFB0D8D0),
    glass = Color(0xC7081818),
    glassBorder = Color(0x6688FFE8),
    shadow = Color(0x80000000),
    track = Color(0x33FFFFFF),
    positive = Color(0xFF9ED4C8),
    onSun = Color(0xFF1A2830),
)

fun resolveLifePlusColors(palette: com.health.lifeplus.data.preferences.LifePalette, dark: Boolean): LifePlusColors =
    when (palette) {
        com.health.lifeplus.data.preferences.LifePalette.SUNSET ->
            if (dark) SunsetDark else SunsetLight
        com.health.lifeplus.data.preferences.LifePalette.TWILIGHT ->
            if (dark) TwilightDark else TwilightLight
        com.health.lifeplus.data.preferences.LifePalette.FOREST ->
            if (dark) ForestDark else ForestLight
        com.health.lifeplus.data.preferences.LifePalette.OCEAN ->
            if (dark) OceanDark else OceanLight
        com.health.lifeplus.data.preferences.LifePalette.AURORA ->
            if (dark) AuroraDark else AuroraLight
    }

val LocalLifePlusColors = staticCompositionLocalOf { SunsetDark }

fun LifePlusColors.isDarkUi(): Boolean = ink.red + ink.green + ink.blue > 2.1f

/**
 * Group/section label color that stays readable on glass/cards in every appearance.
 * Light modes use near-[ink] (pale [sun] washes out on cream backgrounds).
 */
fun LifePlusColors.labelAccent(): Color =
    if (isDarkUi()) {
        sun
    } else {
        ink
    }

/** Secondary text with enough contrast over translucent glass. */
fun LifePlusColors.readableMuted(): Color =
    if (isDarkUi()) {
        muted
    } else {
        Color(
            red = (muted.red * 0.55f + ink.red * 0.45f).coerceIn(0f, 1f),
            green = (muted.green * 0.55f + ink.green * 0.45f).coerceIn(0f, 1f),
            blue = (muted.blue * 0.55f + ink.blue * 0.45f).coerceIn(0f, 1f),
            alpha = 1f,
        )
    }
