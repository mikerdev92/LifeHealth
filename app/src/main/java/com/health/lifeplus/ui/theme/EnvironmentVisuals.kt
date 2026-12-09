package com.health.lifeplus.ui.theme

import androidx.annotation.DrawableRes
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AppEnvironment

@DrawableRes
fun environmentBackgroundRes(environment: AppEnvironment): Int = when (environment) {
    AppEnvironment.GIRL -> R.drawable.bg_env_girl
    AppEnvironment.BOY -> R.drawable.bg_env_boy
    AppEnvironment.LIGHT -> R.drawable.bg_env_light
    AppEnvironment.DARK -> R.drawable.bg_env_dark
    AppEnvironment.SPRING -> R.drawable.bg_env_spring
    AppEnvironment.SUMMER -> R.drawable.bg_env_summer
    AppEnvironment.AUTUMN -> R.drawable.bg_env_autumn
    AppEnvironment.WINTER -> R.drawable.bg_env_winter
}

fun environmentLabel(environment: AppEnvironment): String = when (environment) {
    AppEnvironment.GIRL -> "Girl"
    AppEnvironment.BOY -> "Boy"
    AppEnvironment.LIGHT -> "Light"
    AppEnvironment.DARK -> "Dark"
    AppEnvironment.SPRING -> "Spring"
    AppEnvironment.SUMMER -> "Summer"
    AppEnvironment.AUTUMN -> "Autumn"
    AppEnvironment.WINTER -> "Winter"
}
