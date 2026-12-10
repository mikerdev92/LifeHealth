package com.health.lifeplus.ui.hello

import com.health.lifeplus.ui.components.GlassBackdropHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.GlassCard
import com.health.lifeplus.ui.components.ScenicBackdrop
import com.health.lifeplus.ui.theme.LifePlusTheme
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun HelloRoute(
    viewModel: HelloViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HelloScreen(state)
}

@Composable
fun HelloScreen(state: HelloUiState) {
    val colors = LocalLifePlusColors.current
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        background = { layer ->
            Box(
                layer.background(
                    Brush.verticalGradient(
                        colors = listOf(colors.skyTop, colors.skyMid, colors.skyBottom),
                    ),
                ),
            ) {
                ScenicBackdrop(Modifier.fillMaxSize())
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = stringResource(R.string.app_name),
                    style = LifePlusType.title.copy(color = colors.ink),
                )
                BasicText(
                    text = stringResource(R.string.tagline),
                    style = LifePlusType.body.copy(color = colors.muted),
                    modifier = Modifier.padding(top = 6.dp, bottom = 28.dp),
                )
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    BasicText(
                        text = state.message,
                        style = LifePlusType.display.copy(color = colors.ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { heading() },
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HelloScreenPreview() {
    LifePlusTheme {
        HelloScreen(HelloUiState(message = "Hello World"))
    }
}
