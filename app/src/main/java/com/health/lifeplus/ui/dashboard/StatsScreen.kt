package com.health.lifeplus.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.domain.DashItem
import com.health.lifeplus.domain.ItemPeriodStats
import com.health.lifeplus.domain.StatsChartType
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.TrendLabel
import com.health.lifeplus.domain.formatMagnitude
import com.health.lifeplus.domain.formatMinutes
import com.health.lifeplus.domain.trendPercent
import com.health.lifeplus.ui.components.AnimatedBarChart
import com.health.lifeplus.ui.components.AnimatedDonutChart
import com.health.lifeplus.ui.components.AnimatedLineChart
import com.health.lifeplus.ui.components.ChartPoint
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = Locale.getDefault()
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(bottom = DashboardBarClearance),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(
                stringResource(R.string.stats_title),
                LifePlusType.title,
                modifier = Modifier.semantics { heading() },
            )
            LifeText(stringResource(R.string.stats_intro), LifePlusType.body, muted = true)
            PeriodChips(state.period, viewModel::setPeriod)
            PeriodNavigator(
                from = state.from,
                to = state.to,
                period = state.period,
                locale = locale,
                onShift = viewModel::shiftPeriod,
            )
            if (state.period == StatsPeriod.CUSTOM) {
                CustomPeriodControls(
                    from = state.customFrom,
                    to = state.customTo,
                    locale = locale,
                    onNudgeFrom = viewModel::nudgeCustomFrom,
                    onNudgeTo = viewModel::nudgeCustomTo,
                )
            }
            ChartTypeChips(state.chartType, viewModel::setChartType)
            val bundle = state.bundle
            if (bundle == null) {
                Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                    LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
                }
            } else if (bundle.items.isEmpty()) {
                Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                    LifeText(stringResource(R.string.stats_no_items), LifePlusType.body, muted = true)
                }
            } else {
                bundle.items.forEachIndexed { index, stats ->
                    HabitStatsCard(
                        stats = stats,
                        chartType = state.chartType,
                        period = state.period,
                        locale = locale,
                        entranceIndex = index,
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodChips(selected: StatsPeriod, onSelect: (StatsPeriod) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompactChip(
            label = stringResource(R.string.period_day),
            filled = selected == StatsPeriod.DAY,
            onClick = { onSelect(StatsPeriod.DAY) },
        )
        CompactChip(
            label = stringResource(R.string.period_week),
            filled = selected == StatsPeriod.WEEK,
            onClick = { onSelect(StatsPeriod.WEEK) },
        )
        CompactChip(
            label = stringResource(R.string.period_month),
            filled = selected == StatsPeriod.MONTH,
            onClick = { onSelect(StatsPeriod.MONTH) },
        )
        CompactChip(
            label = stringResource(R.string.period_custom),
            filled = selected == StatsPeriod.CUSTOM,
            onClick = { onSelect(StatsPeriod.CUSTOM) },
        )
    }
}

@Composable
private fun ChartTypeChips(selected: StatsChartType, onSelect: (StatsChartType) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompactChip(
            label = stringResource(R.string.chart_bar),
            filled = selected == StatsChartType.BAR,
            onClick = { onSelect(StatsChartType.BAR) },
        )
        CompactChip(
            label = stringResource(R.string.chart_line),
            filled = selected == StatsChartType.LINE,
            onClick = { onSelect(StatsChartType.LINE) },
        )
        CompactChip(
            label = stringResource(R.string.chart_pie),
            filled = selected == StatsChartType.PIE,
            onClick = { onSelect(StatsChartType.PIE) },
        )
    }
}

@Composable
private fun PeriodNavigator(
    from: LocalDate,
    to: LocalDate,
    period: StatsPeriod,
    locale: Locale,
    onShift: (Int) -> Unit,
) {
    val label = remember(from, to, period, locale) { formatPeriodRange(from, to, period, locale) }
    val prevDesc = stringResource(R.string.period_prev)
    val nextDesc = stringResource(R.string.period_next)
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(16.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        CompactChip(
            label = "‹",
            filled = false,
            onClick = { onShift(-1) },
            modifier = Modifier.semantics { contentDescription = prevDesc },
        )
        LifeText(label, LifePlusType.label)
        CompactChip(
            label = "›",
            filled = false,
            onClick = { onShift(1) },
            modifier = Modifier.semantics { contentDescription = nextDesc },
        )
    }
}

@Composable
private fun CustomPeriodControls(
    from: LocalDate,
    to: LocalDate,
    locale: Locale,
    onNudgeFrom: (Int) -> Unit,
    onNudgeTo: (Int) -> Unit,
) {
    val fmt = remember(locale) { DateTimeFormatter.ofPattern("MMM d, yyyy", locale) }
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(16.dp)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DateNudgeRow(
            title = stringResource(R.string.period_from),
            value = fmt.format(from),
            onNudge = onNudgeFrom,
        )
        DateNudgeRow(
            title = stringResource(R.string.period_to),
            value = fmt.format(to),
            onNudge = onNudgeTo,
        )
    }
}

@Composable
private fun DateNudgeRow(
    title: String,
    value: String,
    onNudge: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LifeText(title, LifePlusType.caption, muted = true, modifier = Modifier.weight(1f))
        CompactChip(label = "−", filled = false, onClick = { onNudge(-1) })
        LifeText(value, LifePlusType.label, modifier = Modifier.padding(horizontal = 10.dp))
        CompactChip(label = "+", filled = false, onClick = { onNudge(1) })
    }
}

@Composable
private fun HabitStatsCard(
    stats: ItemPeriodStats,
    chartType: StatsChartType,
    period: StatsPeriod,
    locale: Locale,
    entranceIndex: Int,
) {
    val tint = itemColor(stats.item.colorKey)
    val points = remember(stats, period, locale) {
        toChartPoints(stats, period, locale)
    }
    val goal = stats.item.goal?.toFloat()
    val goalLabel = goal?.let {
        stringResource(
            R.string.stats_goal_label,
            if (stats.item.duration) formatMinutes(it.toDouble()) else formatCompact(it.toDouble(), stats.item.decimals),
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp)
            .riseIn(entranceIndex.coerceAtMost(6)),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HabitOrb(stats.item.iconKey, tint, diameter = 40.dp)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                LifeText(stats.item.title, LifePlusType.section)
                LifeText(
                    averageCaption(stats, locale),
                    LifePlusType.caption,
                    color = LocalLifePlusColors.current.positive,
                )
            }
            LifeText("›", LifePlusType.section, muted = true)
        }
        when (chartType) {
            StatsChartType.BAR -> AnimatedBarChart(
                points = points,
                color = tint,
                goal = goal,
                goalLabel = goalLabel,
            )
            StatsChartType.LINE -> AnimatedLineChart(
                points = points,
                color = tint,
                goal = goal,
                goalLabel = goalLabel,
            )
            StatsChartType.PIE -> {
                val slices = pieSlices(stats, locale)
                if (slices.isEmpty()) {
                    LifeText(stringResource(R.string.stats_day_empty, "—"), LifePlusType.caption, muted = true)
                } else {
                    AnimatedDonutChart(
                        slices = slices,
                        colors = listOf(
                            tint,
                            itemColor("coral"),
                            itemColor("steps"),
                            itemColor("coffee"),
                            itemColor("sleep"),
                            LocalLifePlusColors.current.sun,
                        ),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StatChip(stringResource(R.string.stats_min), stats.minimum?.let { formatChartValue(it, stats.item) } ?: "—")
            StatChip(stringResource(R.string.stats_max), stats.maximum?.let { formatChartValue(it, stats.item) } ?: "—")
            StatChip(stringResource(R.string.stats_streak), stats.streak.toString())
        }
        LifeText(stats.trendDetail, LifePlusType.caption, muted = true)
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(
        Modifier
            .glassSurface(14.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LifeText(label, LifePlusType.caption, muted = true)
        LifeText(value, LifePlusType.label)
    }
}

@Composable
private fun averageCaption(stats: ItemPeriodStats, locale: Locale): String {
    val avg = stats.average ?: return stringResource(R.string.stats_avg, "—")
    val avgText = if (stats.item.duration) {
        formatMagnitude(avg, stats.item, locale)
    } else {
        val unit = stats.item.unitLabel.takeIf { it.isNotBlank() && it != "times" }.orEmpty()
        val number = formatCompact(avg, stats.item.decimals)
        if (unit.isBlank()) number else "$number $unit/day"
    }
    val pct = trendPercent(stats.average, stats.previousAverage)
    if (pct == null || stats.trendLabel == TrendLabel.NOT_ENOUGH_DATA || stats.trendLabel == TrendLabel.STABLE) {
        return stringResource(R.string.stats_avg, avgText)
    }
    val arrow = if (pct >= 0) "↑" else "↓"
    val signed = if (pct >= 0) "+$pct%" else "${pct}%"
    val detail = when {
        stats.item.duration && abs(avg - (stats.previousAverage ?: avg)) >= 1.0 -> {
            val delta = avg - (stats.previousAverage ?: avg)
            val signedDelta = if (delta >= 0) "+${formatMinutes(abs(delta))}" else "−${formatMinutes(abs(delta))}"
            "$arrow $signedDelta"
        }
        else -> "$arrow $signed"
    }
    return stringResource(R.string.stats_avg_trend, avgText, detail)
}

private fun toChartPoints(
    stats: ItemPeriodStats,
    period: StatsPeriod,
    locale: Locale,
): List<ChartPoint> {
    val dayFmt = DateTimeFormatter.ofPattern(if (period == StatsPeriod.MONTH) "d" else "E", locale)
    val showValues = stats.points.size <= 14
    return stats.points.map { point ->
        ChartPoint(
            label = dayFmt.format(point.date),
            value = if (point.hasData) point.total.toFloat() else null,
            valueLabel = if (showValues && point.hasData) formatChartValue(point.total, stats.item) else null,
        )
    }
}

private fun pieSlices(stats: ItemPeriodStats, locale: Locale): List<Pair<String, Float>> {
    val hasGoal = stats.item.goal != null && stats.goalMetDays + stats.goalMissDays > 0
    if (hasGoal) {
        return listOf(
            "Met" to stats.goalMetDays.toFloat().coerceAtLeast(0.001f),
            "Missed" to stats.goalMissDays.toFloat().coerceAtLeast(0.001f),
        )
    }
    val dayFmt = DateTimeFormatter.ofPattern("E", locale)
    return stats.points
        .filter { it.hasData && it.total > 0 }
        .map { dayFmt.format(it.date) to it.total.toFloat() }
}

private fun formatChartValue(value: Double, item: DashItem): String {
    if (item.duration) {
        val total = value.roundToInt().coerceAtLeast(0)
        val hours = total / 60
        val minutes = total % 60
        return "%d:%02d".format(hours, minutes)
    }
    return formatCompact(value, item.decimals)
}

private fun formatPeriodRange(
    from: LocalDate,
    to: LocalDate,
    period: StatsPeriod,
    locale: Locale,
): String {
    val short = DateTimeFormatter.ofPattern("MMM d", locale)
    val long = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
    return when (period) {
        StatsPeriod.DAY -> long.format(from)
        StatsPeriod.MONTH -> DateTimeFormatter.ofPattern("MMMM yyyy", locale).format(from)
        else -> if (from.year == to.year) {
            "${short.format(from)} – ${short.format(to)}, ${from.year}"
        } else {
            "${long.format(from)} – ${long.format(to)}"
        }
    }
}

private fun formatCompact(value: Double, decimals: Int): String {
    val places = decimals.coerceIn(0, 2)
    val factor = when (places) {
        0 -> 1.0
        1 -> 10.0
        else -> 100.0
    }
    val rounded = kotlin.math.round(value * factor) / factor
    return if (places <= 0) rounded.roundToInt().toString()
    else String.format(Locale.getDefault(), "%.${places}f", rounded)
}
