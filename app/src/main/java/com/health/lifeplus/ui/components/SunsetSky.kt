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
import com.health.lifeplus.ui.theme.LifePlusColors
import com.health.lifeplus.ui.theme.LocalAmbientEffect
import com.health.lifeplus.ui.theme.LocalAppEnvironment
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.environmentBackgroundRes

/** The still sky: the environment's photo under a color veil. */
@Composable
fun SunsetSky(modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    val environment = LocalAppEnvironment.current
    Box(modifier) {
        Image(
            painter = painterResource(environmentBackgroundRes(environment)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(*skyVeil(colors)),
                ),
        )
    }
}

/** The color veil over the photo, also used for the blurred copy glass panels show. */
internal fun skyVeil(colors: LifePlusColors): Array<Pair<Float, Color>> = arrayOf(
    0.00f to Color.Transparent,
    0.22f to colors.skyTop.copy(alpha = 0.12f),
    0.55f to colors.skyMid.copy(alpha = 0.55f),
    0.82f to colors.skyBottom.copy(alpha = 0.92f),
    1.00f to colors.skyBottom,
)

/**
 * Living layer over the sky: flowing glow + snow / rain / sparkles / wind / petals. It moves
 * every frame, so it stays out of the layer that glass panels refract: otherwise each frame
 * would redo the glass of every panel on the page.
 */
@Composable
fun SkyAtmosphere(modifier: Modifier = Modifier) {
    LivingAtmosphere(
        effect = LocalAmbientEffect.current,
        colors = LocalLifePlusColors.current,
        dark = LocalAppEnvironment.current.usesDarkTheme,
        modifier = modifier,
    )
}
