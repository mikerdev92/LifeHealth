package com.health.lifeplus.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.health.lifeplus.R
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@DrawableRes
fun brandIconRes(key: String): Int? =
    com.health.lifeplus.domain.habitIconRes(key) ?: when (key) {
        "water" -> R.drawable.ic_art_water
        "coffee" -> R.drawable.ic_art_coffee
        "cigarettes" -> R.drawable.ic_habit_cigarette
        "steps" -> R.drawable.ic_habit_steps
        "sleep" -> R.drawable.ic_art_sleep
        "moon" -> R.drawable.ic_art_moon
        "reading" -> R.drawable.ic_art_reading
        "home" -> R.drawable.ic_art_home
        "stats" -> R.drawable.ic_art_chart
        "settings" -> R.drawable.ic_art_settings
        "spark" -> R.drawable.ic_art_star
        "person" -> R.drawable.ic_art_profile
        "me" -> R.drawable.ic_art_me
        "calendar" -> R.drawable.ic_art_calendar
        "plus" -> R.drawable.ic_art_plus
        "leaf" -> R.drawable.ic_art_sprout
        "check" -> R.drawable.ic_art_check
        "clock" -> R.drawable.ic_art_clock
        "best_time" -> R.drawable.ic_art_best_time
        "settings_nav" -> R.drawable.ic_art_settings_nav
        else -> null
    }

@Composable
fun BrandIcon(
    key: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val res = brandIconRes(key)
    if (res != null) {
        Image(
            painter = painterResource(res),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    } else {
        Glyph(key, LocalLifePlusColors.current.sun, modifier)
    }
}
