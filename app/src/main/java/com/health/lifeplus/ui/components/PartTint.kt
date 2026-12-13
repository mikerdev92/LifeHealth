package com.health.lifeplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.health.lifeplus.data.preferences.AmbientEffect
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.domain.EffectsLevel

/** Soft colors that tell the parts of a page apart instead of plain white panels. */
object PartTints {
    val Low = Color(0xFF4F8FE8)
    val Medium = Color(0xFFF0A23A)
    val High = Color(0xFF9B6BF2)
    val Device = Color(0xFF2FB67C)
    val Access = Color(0xFF3FA7C9)
    val Language = Color(0xFFE0708C)
}

/** Each living-background choice on the Appearance page has its own color. */
fun ambientTint(effect: AmbientEffect): Color = when (effect) {
    AmbientEffect.AUTO -> Color(0xFF8A7FD6)
    AmbientEffect.SNOW -> Color(0xFF6FA8DC)
    AmbientEffect.RAIN -> Color(0xFF4E86C4)
    AmbientEffect.SHINE -> Color(0xFFF0B429)
    AmbientEffect.WIND -> Color(0xFF4DB6A4)
    AmbientEffect.PETALS -> Color(0xFFE57FA6)
    AmbientEffect.OFF -> Color(0xFF9A928A)
}

/** Each environment tile on the Appearance page has a color that matches its theme. */
fun environmentTint(environment: AppEnvironment): Color = when (environment) {
    AppEnvironment.GIRL -> Color(0xFFE57FA6)
    AppEnvironment.BOY -> Color(0xFF4F8FE8)
    AppEnvironment.LIGHT -> Color(0xFFF0B429)
    AppEnvironment.DARK -> Color(0xFF6B5FB5)
    AppEnvironment.SPRING -> Color(0xFF5CB85C)
    AppEnvironment.SUMMER -> Color(0xFFF08A3A)
    AppEnvironment.AUTUMN -> Color(0xFFC0703A)
    AppEnvironment.WINTER -> Color(0xFF6FA8DC)
}

/** Each effects level has its own color in the Low / Medium / High picker. */
fun effectsTint(level: EffectsLevel): Color = when (level) {
    EffectsLevel.LOW -> PartTints.Low
    EffectsLevel.MEDIUM -> PartTints.Medium
    EffectsLevel.HIGH -> PartTints.High
}

/**
 * A light wash of [tint] with a thin border of the same color. It sits on top of the
 * glass (blurred on Medium and High, flat on Low), so the color shows in every level and
 * in both light and dark themes. [selected] makes the wash and border stronger.
 */
fun Modifier.partTint(tint: Color, shape: Shape, selected: Boolean = false): Modifier = this
    .background(tint.copy(alpha = if (selected) 0.22f else 0.10f), shape)
    .border(if (selected) 1.5.dp else 1.dp, tint.copy(alpha = if (selected) 0.70f else 0.28f), shape)
