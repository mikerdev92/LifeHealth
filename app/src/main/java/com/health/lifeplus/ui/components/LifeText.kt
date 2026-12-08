package com.health.lifeplus.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun LifeText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    color: Color? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val colors = LocalLifePlusColors.current
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color ?: if (muted) colors.muted else colors.ink),
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}
