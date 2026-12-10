package com.health.lifeplus.ui.theme

import androidx.compose.ui.graphics.Color
import com.health.lifeplus.data.preferences.AppEnvironment

class TitleLook(val colors: List<Color>, val outline: Color, val glow: Color)

/** Title gradient per Appearance background, picked to contrast with the photo behind the header. */
fun titleLook(environment: AppEnvironment, dark: Boolean): TitleLook = when (environment) {
    // Saturated blue sky / deep orange leaves: bright cream-gold letters with a dark rim.
    AppEnvironment.SUMMER -> TitleLook(
        listOf(Color(0xFFFFFFFF), Color(0xFFFFE27A), Color(0xFFFFB04D), Color(0xFFFFF3C4)),
        outline = Color(0xCC0B2A4A),
        glow = Color(0x880B2A4A),
    )
    AppEnvironment.AUTUMN -> TitleLook(
        listOf(Color(0xFFFFFBEF), Color(0xFFFFE08A), Color(0xFFFFC98A), Color(0xFFFFFFFF)),
        outline = Color(0xCC3A1600),
        glow = Color(0x883A1600),
    )
    // Light blue backgrounds: deep navy → royal blue → teal.
    AppEnvironment.BOY, AppEnvironment.WINTER -> TitleLook(
        listOf(Color(0xFF0D2F66), Color(0xFF1A5BC4), Color(0xFF00707A), Color(0xFF283593)),
        outline = Color(0xD9FFFFFF),
        glow = Color(0x661A5BC4),
    )
    // Pink background: plum → magenta → raspberry.
    AppEnvironment.GIRL -> TitleLook(
        listOf(Color(0xFF5E1A8C), Color(0xFFB0186A), Color(0xFFD02A5A), Color(0xFF7A1F9A)),
        outline = Color(0xD9FFFFFF),
        glow = Color(0x66B0186A),
    )
    // Spring greenery: forest green → deep rose.
    AppEnvironment.SPRING -> TitleLook(
        listOf(Color(0xFF1F5E2A), Color(0xFF3C8A2E), Color(0xFFB8325A), Color(0xFF2E6B3A)),
        outline = Color(0xD9FFFFFF),
        glow = Color(0x553C8A2E),
    )
    else -> if (dark) {
        TitleLook(
            listOf(Color(0xFFFFE3A3), Color(0xFFFFB86B), Color(0xFFFF8A80), Color(0xFFFFD27A)),
            outline = Color(0xB3000000),
            glow = Color(0x66FFB86B),
        )
    } else {
        TitleLook(
            listOf(Color(0xFFB4532A), Color(0xFFE0782F), Color(0xFFD9485F), Color(0xFF9A4A1E)),
            outline = Color(0xD9FFFFFF),
            glow = Color(0x55E0782F),
        )
    }
}

