package com.health.lifeplus.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.health.lifeplus.R
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun SunsetSky(modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    Box(modifier) {
        Image(
            painter = painterResource(R.drawable.bg_header_leaves),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.18f to colors.skyTop.copy(alpha = 0.18f),
                        0.38f to colors.skyMid.copy(alpha = 0.72f),
                        0.58f to colors.skyBottom,
                        1.00f to colors.skyBottom,
                    ),
                ),
        )
    }
}
