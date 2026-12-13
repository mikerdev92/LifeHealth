package com.health.lifeplus.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.domain.EffectsLevel
import com.health.lifeplus.ui.components.GlossyButtonSurface
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glossyButtonInk
import com.health.lifeplus.ui.me.EffectsPanel
import com.health.lifeplus.ui.me.EffectsViewModel
import com.health.lifeplus.ui.theme.LifePlusType

/**
 * Last step of the first profile: the device check and its recommended glass / animation
 * level, already selected. The choice can be changed later in Settings › Appearance.
 */
@Composable
fun EffectsSetupPage(
    onDone: (EffectsLevel) -> Unit,
    viewModel: EffectsViewModel = hiltViewModel(),
) {
    val check by viewModel.check.collectAsStateWithLifecycle()
    // Follows the recommendation until the user taps a level themselves.
    var picked by rememberSaveable { mutableStateOf<EffectsLevel?>(null) }
    val maxLevel = check?.recommendation?.level ?: viewModel.recommended()
    // The full check can lower the cap after a pick; never keep a level the device cannot run.
    val selected = picked?.let { minOf(it, maxLevel) } ?: maxLevel
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF3EFFA)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 24.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LifeText(stringResource(R.string.effects_setup_title), LifePlusType.title, color = ProfileFormInk)
                LifeText(stringResource(R.string.effects_setup_body), LifePlusType.body, color = ProfileFormMuted)
                EffectsPanel(
                    selected = selected,
                    onSelect = { picked = it },
                    check = check,
                    maxLevel = maxLevel,
                )
            }
            val label = stringResource(R.string.effects_setup_continue)
            GlossyButtonSurface(
                onClick = { onDone(selected) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .height(54.dp),
                filled = true,
                minHeight = 54.dp,
                contentDescription = label,
            ) {
                LifeText(label, LifePlusType.label, color = glossyButtonInk(true))
            }
        }
    }
}
