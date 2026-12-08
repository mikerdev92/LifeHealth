package com.health.lifeplus.ui.dashboard

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.health.lifeplus.domain.bucketDayPoints
import com.health.lifeplus.domain.buildStatsAdvice
import com.health.lifeplus.domain.categoryDisplayTitle
import com.health.lifeplus.domain.formatMagnitude
import com.health.lifeplus.domain.formatMinutes
import com.health.lifeplus.domain.groupByTrackingCategory
import com.health.lifeplus.domain.trendPercent
import com.health.lifeplus.ui.components.AnimatedBarChart
import com.health.lifeplus.ui.components.AnimatedLineChart
import com.health.lifeplus.ui.components.BrandIcon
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

private const val CATEGORY_ALL = "all"

@Composable
fun StatsScreen(
    onOpenMe: () -> Unit,
    viewModel: StatsViewModel = hiltViewModel(),
    phoneAccessViewModel: PhoneAccessPromptViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val phoneAccess by phoneAccessViewModel.uiState.collectAsStateWithLifecycle()
    val locale = Locale.getDefault()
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
            StatsHeader(onOpenMe)
            StatsControls(
                frequency = state.frequency,
                from = state.from,
                to = state.to,
                locale = locale,
                onFrequency = viewModel::setFrequency,
                onShift = viewModel::shiftRange,
                onRange = viewModel::setRange,
            )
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
                StatsChartList(
                    items = bundle.items,
                    chartType = state.chartType,
                    frequency = state.frequency,
                    today = state.today,
                    locale = locale,
                    phoneAccess = phoneAccess.access,
                    onChartType = viewModel::setChartType,
                )
            }
        }
    }
}

@Composable
private fun StatsChartList(
    items: List<ItemPeriodStats>,
    chartType: StatsChartType,
    frequency: StatsPeriod,
    today: LocalDate,
    locale: Locale,
    phoneAccess: PhoneAccessState,
    onChartType: (StatsChartType) -> Unit,
) {
    val groups = remember(items) {
        groupByTrackingCategory(items) { it.item.category }
    }
    var selectedCategory by rememberSaveable { mutableStateOf(CATEGORY_ALL) }
    LaunchedEffect(groups) {
        if (selectedCategory != CATEGORY_ALL && groups.none { it.first == selectedCategory }) {
            selectedCategory = CATEGORY_ALL
        }
    }
    val visibleGroups = if (selectedCategory == CATEGORY_ALL) {
        groups
    } else {
        groups.filter { it.first == selectedCategory }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(26.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsCategoryChip(
                label = stringResource(R.string.category_all),
                selected = selectedCategory == CATEGORY_ALL,
                onClick = { selectedCategory = CATEGORY_ALL },
            )
            groups.forEach { (key, _) ->
                StatsCategoryChip(
                    label = categoryDisplayTitle(key),
                    selected = selectedCategory == key,
                    onClick = { selectedCategory = key },
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PeriodChip(
                label = stringResource(R.string.chart_bar),
                selected = chartType == StatsChartType.BAR,
                onClick = { onChartType(StatsChartType.BAR) },
                modifier = Modifier.weight(1f),
            )
            PeriodChip(
                label = stringResource(R.string.chart_line),
                selected = chartType == StatsChartType.LINE,
                onClick = { onChartType(StatsChartType.LINE) },
                modifier = Modifier.weight(1f),
            )
        }
        if (visibleGroups.isEmpty()) {
            LifeText(stringResource(R.string.category_empty), LifePlusType.body, muted = true)
        } else {
            var rowIndex = 0
            visibleGroups.forEach { (_, statsItems) ->
                statsItems.forEach { stats ->
                    HabitStatsCard(
                        stats = stats,
                        chartType = chartType,
                        frequency = frequency,
                        today = today,
                        locale = locale,
                        phoneAccess = phoneAccess,
                        entranceIndex = rowIndex,
                    )
                    rowIndex += 1
                }
            }
        }
    }
}

@Composable
private fun StatsCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(if (selected) Color(0xFF3A261C) else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(
            label,
            LifePlusType.label,
            color = if (selected) Color.White else Color(0xFF8A7568),
        )
    }
}

@Composable
private fun StatsHeader(onOpenMe: () -> Unit) {
    val settingsDescription = stringResource(R.string.open_settings)
    Row(Modifier.riseIn(0), verticalAlignment = Alignment.CenterVertically) {
        BrandIcon("leaf", Modifier.size(42.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            LifeText(
                stringResource(R.string.stats_title),
                LifePlusType.section,
                modifier = Modifier.semantics { heading() },
            )
            LifeText(stringResource(R.string.stats_intro), LifePlusType.caption, muted = true)
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenMe)
                .semantics { contentDescription = settingsDescription },
            contentAlignment = Alignment.Center,
        ) {
            BrandIcon("settings", Modifier.size(32.dp), contentDescription = null)
        }
    }
}

@Composable
private fun StatsControls(
    frequency: StatsPeriod,
    from: LocalDate,
    to: LocalDate,
    locale: Locale,
    onFrequency: (StatsPeriod) -> Unit,
    onShift: (Int) -> Unit,
    onRange: (LocalDate, LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val rangeLabel = remember(from, to, locale) { formatRangeLabel(from, to, locale) }
    val prevDesc = stringResource(R.string.period_prev)
    val nextDesc = stringResource(R.string.period_next)
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(26.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PeriodChip(
                label = stringResource(R.string.period_day),
                selected = frequency == StatsPeriod.DAY,
                onClick = { onFrequency(StatsPeriod.DAY) },
                modifier = Modifier.weight(1f),
            )
            PeriodChip(
                label = stringResource(R.string.period_week),
                selected = frequency == StatsPeriod.WEEK,
                onClick = { onFrequency(StatsPeriod.WEEK) },
                modifier = Modifier.weight(1f),
            )
            PeriodChip(
                label = stringResource(R.string.period_month),
                selected = frequency == StatsPeriod.MONTH,
                onClick = { onFrequency(StatsPeriod.MONTH) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.72f))
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NavChevron(
                label = "‹",
                description = prevDesc,
                onClick = { onShift(-1) },
            )
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val start = LocalDate.of(year, month + 1, day)
                                DatePickerDialog(
                                    context,
                                    { _, endYear, endMonth, endDay ->
                                        onRange(start, LocalDate.of(endYear, endMonth + 1, endDay))
                                    },
                                    to.year,
                                    to.monthValue - 1,
                                    to.dayOfMonth,
                                ).apply {
                                    datePicker.maxDate = System.currentTimeMillis()
                                    setTitle(context.getString(R.string.period_to))
                                }.show()
                            },
                            from.year,
                            from.monthValue - 1,
                            from.dayOfMonth,
                        ).apply {
                            datePicker.maxDate = System.currentTimeMillis()
                            setTitle(context.getString(R.string.period_from))
                        }.show()
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LifeText(rangeLabel, LifePlusType.label)
            }
            NavChevron(
                label = "›",
                description = nextDesc,
                onClick = { onShift(1) },
            )
        }
    }
}

@Composable
private fun PeriodChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(if (selected) Color(0xFF3A261C) else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(
            label,
            LifePlusType.label,
            color = if (selected) Color.White else Color(0xFF8A7568),
        )
    }
}

@Composable
private fun NavChevron(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        LifeText(label, LifePlusType.section, color = Color(0xFF3A261C))
    }
}

@Composable
private fun HabitStatsCard(
    stats: ItemPeriodStats,
    chartType: StatsChartType,
    frequency: StatsPeriod,
    today: LocalDate,
    locale: Locale,
    phoneAccess: PhoneAccessState,
    entranceIndex: Int,
) {
    val tint = itemColor(stats.item.colorKey)
    val colors = LocalLifePlusColors.current
    val points = remember(stats, frequency, locale) {
        toChartPoints(stats, frequency, locale)
    }
    val goal = stats.item.goal?.toFloat()
    val goalLabel = goal?.let {
        stringResource(
            R.string.stats_goal_label,
            if (stats.item.duration) formatMinutes(it.toDouble()) else formatCompact(it.toDouble(), stats.item.decimals),
        )
    }
    val minText = stats.minimum?.let { formatChartValue(it, stats.item) } ?: "—"
    val maxText = stats.maximum?.let { formatChartValue(it, stats.item) } ?: "—"
    val advice = remember(stats, today) { buildStatsAdvice(stats, today) }
    val denied = phoneAccess.deniedFor(stats.item.builtInKey)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(14.dp)
            .riseIn(entranceIndex.coerceAtMost(6)),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LifeText(
                categoryDisplayTitle(stats.item.category),
                LifePlusType.label,
                color = colors.sun,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            LifeText(
                "${stringResource(R.string.stats_min)} $minText",
                LifePlusType.caption,
                muted = true,
            )
            LifeText(
                "${stringResource(R.string.stats_max)} $maxText",
                LifePlusType.caption,
                muted = true,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            HabitOrb(stats.item.iconKey, tint, diameter = 40.dp)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LifeText(stats.item.title, LifePlusType.section, modifier = Modifier.weight(1f))
                    if (denied) {
                        LifeText(
                            stringResource(R.string.not_allowed),
                            LifePlusType.caption,
                            color = itemColor("coral"),
                        )
                    }
                }
                LifeText(
                    averageCaption(stats, locale),
                    LifePlusType.caption,
                    color = if (denied) itemColor("coral") else colors.positive,
                )
            }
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
        }
        LifeText(
            advice.message,
            LifePlusType.caption,
            color = if (advice.positive) colors.positive else Color(0xFFC45C3A),
        )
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
    frequency: StatsPeriod,
    locale: Locale,
): List<ChartPoint> {
    val bucketed = bucketDayPoints(stats.points, frequency)
    val dayFmt = when (frequency) {
        StatsPeriod.MONTH -> DateTimeFormatter.ofPattern("MMM", locale)
        StatsPeriod.WEEK -> DateTimeFormatter.ofPattern("MMM d", locale)
        else -> DateTimeFormatter.ofPattern(
            if (bucketed.size > 14) "d" else "E",
            locale,
        )
    }
    return bucketed.map { point ->
        ChartPoint(
            label = dayFmt.format(point.date),
            value = if (point.hasData) point.total.toFloat() else null,
            valueLabel = if (point.hasData) formatChartValue(point.total, stats.item) else null,
        )
    }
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

private fun formatRangeLabel(from: LocalDate, to: LocalDate, locale: Locale): String {
    val short = DateTimeFormatter.ofPattern("MMM d", locale)
    val long = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
    return if (from == to) {
        long.format(from)
    } else if (from.year == to.year) {
        "${short.format(from)} – ${short.format(to)}, ${from.year}"
    } else {
        "${long.format(from)} – ${long.format(to)}"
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
