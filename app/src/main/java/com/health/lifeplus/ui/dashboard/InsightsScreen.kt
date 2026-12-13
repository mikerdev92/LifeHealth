package com.health.lifeplus.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.domain.InsightFinding
import com.health.lifeplus.domain.InsightTone
import com.health.lifeplus.domain.InsightsReport
import com.health.lifeplus.domain.StatusNote
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.OnScreen
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.theme.LifePlusColors
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor

/**
 * Insights: today's counts, what to do next, what went over the top, habits left behind
 * lately, and this week's trends. (Per-habit charts live on Stats.) All built off the main thread.
 */
@Composable
fun InsightsScreen(
    onOpenMe: () -> Unit,
    onOpenHabit: (Long) -> Unit,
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
            val report = state.report
            if (state.loading || report == null) {
                Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                    LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
                }
            } else {
                ReportSections(report, state.findings, onOpenHabit)
            }
        }
    }
}

@Composable
private fun ReportSections(
    report: InsightsReport,
    findings: List<InsightFinding>,
    onOpenHabit: (Long) -> Unit,
) {
    val labels = report.labels
    TodayCard(report)

    SectionTitle("check", labels.nextTitle, labels.nextSubtitle)
    if (report.actions.isEmpty()) {
        Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp)) {
            LifeText(labels.nextEmpty, LifePlusType.body, muted = true)
        }
    } else {
        report.actions.forEachIndexed { index, note ->
            NoteCard(note, index, onOpenHabit)
        }
    }

    if (report.tooMuch.isNotEmpty()) {
        SectionTitle("spark", labels.tooMuchTitle)
        report.tooMuch.forEachIndexed { index, note -> NoteCard(note, index, onOpenHabit) }
    }

    if (report.lately.isNotEmpty()) {
        SectionTitle("clock", labels.latelyTitle)
        report.lately.forEachIndexed { index, note ->
            OnScreen(placeholderHeight = 80.dp, eager = index < 2) { NoteCard(note, index, onOpenHabit) }
        }
    }

    if (findings.isNotEmpty()) {
        SectionTitle("stats", labels.trendsTitle)
        findings.forEachIndexed { index, finding ->
            OnScreen(placeholderHeight = 96.dp) { InsightCard(finding, index) }
        }
    }
}

@Composable
private fun SectionTitle(icon: String, title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 10.dp, start = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(icon, Modifier.size(22.dp))
            LifeText(
                title,
                LifePlusType.section,
                modifier = Modifier.padding(start = 8.dp).semantics { heading() },
            )
        }
        if (!subtitle.isNullOrBlank()) {
            LifeText(subtitle, LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun TodayCard(report: InsightsReport) {
    val colors = LocalLifePlusColors.current
    val labels = report.labels
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp)
            .riseIn(0),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LifeText(labels.todayTitle, LifePlusType.section, modifier = Modifier.weight(1f))
            LifeText(report.hoursLeftText, LifePlusType.caption, muted = true)
        }
        LifeText(report.summary, LifePlusType.body)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CountTile(report.counts.done, labels.countDone, colors.positive, Modifier.weight(1f))
            CountTile(report.counts.inProgress, labels.countInProgress, colors.sun, Modifier.weight(1f))
            CountTile(report.counts.notStarted, labels.countNotStarted, colors.muted, Modifier.weight(1f))
            CountTile(report.counts.over, labels.countOver, itemColor("coral"), Modifier.weight(1f))
        }
    }
}

@Composable
private fun CountTile(count: Int, label: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LifeText(count.toString(), LifePlusType.value, color = accent)
        LifeText(label, LifePlusType.caption, muted = true, maxLines = 2)
    }
}

@Composable
private fun NoteCard(note: StatusNote, index: Int, onOpenHabit: (Long) -> Unit) {
    val colors = LocalLifePlusColors.current
    val accent = toneColor(note.tone, colors)
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .clickable { onOpenHabit(note.itemId) }
            .padding(14.dp)
            .riseIn(index),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Tone stripe: coral for "stop / too much", sun for "do this next".
        Box(
            Modifier
                .size(width = 4.dp, height = 40.dp)
                .background(accent, RoundedCornerShape(2.dp)),
        )
        HabitOrb(
            iconKey = note.iconKey,
            tint = itemColor(note.colorKey),
            diameter = 40.dp,
            modifier = Modifier.padding(start = 10.dp),
        )
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            LifeText(note.title, LifePlusType.label, color = accent)
            LifeText(note.body, LifePlusType.body, muted = true, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private fun toneColor(tone: InsightTone, colors: LifePlusColors): Color = when (tone) {
    InsightTone.POSITIVE -> colors.positive
    InsightTone.CAUTION -> itemColor("coral")
    InsightTone.NEUTRAL -> colors.sun
}

@Composable
private fun InsightCard(finding: InsightFinding, index: Int) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(finding.colorKey)
    val accent = toneColor(finding.tone, colors)
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp, partColor = tint)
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
