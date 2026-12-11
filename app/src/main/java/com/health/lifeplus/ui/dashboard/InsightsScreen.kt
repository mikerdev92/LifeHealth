package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.OnScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.domain.InsightFinding
import com.health.lifeplus.domain.InsightTone
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor

@Composable
fun InsightsScreen(
    onOpenMe: () -> Unit,
    viewModel: InsightsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifePlusPageHeader(
                title = stringResource(R.string.insights_title),
                subtitle = stringResource(R.string.insights_intro),
                onOpenSettings = onOpenMe,
            )
            if (state.loading) {
                Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                    LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
                }
            } else {
                state.findings.forEachIndexed { index, finding ->
                    OnScreen(placeholderHeight = 96.dp, eager = index < 3) { InsightCard(finding, index) }
                }
            }
        }
    }
}

@Composable
private fun InsightCard(finding: InsightFinding, index: Int) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(finding.colorKey)
    val accent = when (finding.tone) {
        InsightTone.POSITIVE -> colors.positive
        InsightTone.CAUTION -> itemColor("coral")
        InsightTone.NEUTRAL -> colors.sun
    }
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(14.dp)
            .riseIn(index),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HabitOrb(iconKey = finding.iconKey, tint = tint, diameter = 42.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            LifeText(finding.title, LifePlusType.section, color = accent)
            LifeText(
                finding.body,
                LifePlusType.body,
                muted = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
