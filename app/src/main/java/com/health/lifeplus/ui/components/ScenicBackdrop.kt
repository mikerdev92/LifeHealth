package com.health.lifeplus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun ScenicBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
        val sunCenter = Offset(size.width * 0.78f, size.height * 0.13f)
        val sunRadius = size.minDimension * 0.10f
        drawCircle(color = colors.sunGlow, radius = sunRadius * 2.6f, center = sunCenter)
        drawCircle(color = colors.sun, radius = sunRadius, center = sunCenter)
        fun ridge(crest: Float, alpha: Float) {
            val path = Path().apply {
                moveTo(0f, size.height * (crest + 0.08f))
                quadraticTo(
                    size.width * 0.22f,
                    size.height * (crest - 0.05f),
                    size.width * 0.48f,
                    size.height * (crest + 0.02f),
                )
                quadraticTo(
                    size.width * 0.74f,
                    size.height * (crest + 0.08f),
                    size.width,
                    size.height * crest,
                )
                lineTo(size.width, size.height * (crest + 0.16f))
                lineTo(0f, size.height * (crest + 0.16f))
                close()
            }
            drawPath(path, colors.ridge.copy(alpha = alpha))
        }
        ridge(crest = 0.20f, alpha = 0.45f)
        ridge(crest = 0.27f, alpha = 0.78f)
    }
}
