package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.data.text.LocalAppLocale
import com.health.lifeplus.ui.components.OnScreen
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.domain.AnalysisNote
import com.health.lifeplus.domain.AnalysisRange
import com.health.lifeplus.domain.Daypart
import com.health.lifeplus.domain.HabitAnalysis
import com.health.lifeplus.domain.InsightTone
import com.health.lifeplus.domain.StatsPeriod
import com.health.lifeplus.domain.TrendLabel
import com.health.lifeplus.domain.bucketDayPoints
import com.health.lifeplus.domain.HabitReference
import com.health.lifeplus.domain.formatClock
import com.health.lifeplus.domain.formatMagnitude
import com.health.lifeplus.domain.formatMinutes
import com.health.lifeplus.domain.model.GoalType
import com.health.lifeplus.ui.components.AnimatedBarChart
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.ChartPoint
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.components.riseIn
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val WarnColor = Color(0xFFE5484D)

/** Analysis page for one habit, opened from a Stats card. */
@Composable
fun HabitDetailScreen(
    itemId: Long,
    onBack: () -> Unit,
    viewModel: HabitDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId) { viewModel.open(itemId) }
    BackHandler(onBack = onBack)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val analysis = state.analysis
    val locale = LocalAppLocale.current

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance + 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsPageHeader(
                title = analysis?.item?.title ?: stringResource(R.string.habit_analysis_title),
                subtitle = stringResource(R.string.habit_analysis_subtitle),
                onBack = onBack,
            )
            when {
                analysis == null -> Box(Modifier.fillMaxWidth().glassSurface(22.dp).padding(22.dp)) {
                    LifeText(
                        stringResource(if (state.missing) R.string.habit_analysis_missing else R.string.loading_today),
                        LifePlusType.body,
                        muted = true,
                    )
                }
                else -> {
                    // Each card is built only near the screen (fewer at once on Low effects).
                    OnScreen(eager = true) { HeroCard(analysis, state.range, viewModel::setRange, locale) }
                    OnScreen(eager = true, placeholderHeight = 260.dp) { CompletionCard(analysis, Modifier.riseIn(1)) }
                    OnScreen(placeholderHeight = 300.dp) { TrendCard(analysis, locale, Modifier.riseIn(2)) }
                    OnScreen(placeholderHeight = 320.dp) { CalendarCard(analysis, Modifier.riseIn(3)) }
                    OnScreen(placeholderHeight = 260.dp) { TimeOfDayCard(analysis, Modifier.riseIn(4)) }
                    OnScreen(placeholderHeight = 220.dp) { WeekdayCard(analysis, locale, Modifier.riseIn(5)) }
                    OnScreen(placeholderHeight = 240.dp) { BestTimeCard(analysis, state.reminders, locale, Modifier.riseIn(6)) }
                    OnScreen(placeholderHeight = 420.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { GuidanceCards(analysis) }
                    }
                    state.reference?.let { reference ->
                        OnScreen(placeholderHeight = 280.dp) { ReferenceCard(reference, Modifier.riseIn(9)) }
                    }
                    OnScreen(placeholderHeight = 260.dp) { NotesCard(analysis.notes) }
                    LifeText(
                        stringResource(R.string.habit_analysis_source, analysis.guidance.source),
                        LifePlusType.caption,
                        muted = true,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- hero

@Composable
private fun HeroCard(
    analysis: HabitAnalysis,
    range: AnalysisRange,
    onRange: (AnalysisRange) -> Unit,
    locale: Locale,
) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(analysis.item.colorKey)
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(24.dp, partColor = tint)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HabitOrb(analysis.item.iconKey, tint, diameter = 56.dp)
        LifeText(
            analysis.average?.let { formatMagnitude(it, analysis.item, locale) } ?: "—",
            LifePlusType.big,
        )
        LifeText(
            stringResource(R.string.habit_analysis_avg_caption, analysis.daysInRange),
            LifePlusType.caption,
            muted = true,
        )
        VerdictPill(analysis.verdictTitle, analysis.verdictTone)
        LifeText(
            analysis.summary,
            LifePlusType.label,
            muted = true,
            modifier = Modifier.padding(top = 2.dp),
        )
        Row(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(colors.ink.copy(alpha = 0.08f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            listOf(
                AnalysisRange.WEEK to R.string.habit_range_week,
                AnalysisRange.MONTH to R.string.habit_range_month,
                AnalysisRange.QUARTER to R.string.habit_range_quarter,
            ).forEach { (value, label) ->
                val selected = value == range
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) colors.sun else Color.Transparent)
                        .clickableNoRipple { onRange(value) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LifeText(
                        stringResource(label),
                        LifePlusType.label,
                        color = if (selected) colors.onSun else colors.ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerdictPill(text: String, tone: InsightTone) {
    val color = toneColor(tone)
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        LifeText(text, LifePlusType.label, color = color)
    }
}

// ---------------------------------------------------------------- completion

@Composable
private fun CompletionCard(analysis: HabitAnalysis, modifier: Modifier = Modifier) {
    val tint = itemColor(analysis.item.colorKey)
    val rate = analysis.completionRate ?: analysis.loggedRate
    val ringLabel = stringResource(
        if (analysis.hasGoal) R.string.habit_analysis_goal_met else R.string.habit_analysis_logged,
    )
    SectionCard(stringResource(R.string.habit_analysis_completion), "check", modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompletionRing(rate, tint, ringLabel)
            Column(
                Modifier.padding(start = 16.dp).weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (analysis.hasGoal) {
                    StatLine(
                        stringResource(R.string.habit_analysis_goal_days),
                        "${analysis.metDays} / ${analysis.daysInRange}",
                    )
                }
                StatLine(
                    stringResource(R.string.habit_analysis_logged_days),
                    "${analysis.loggedDays} / ${analysis.daysInRange}",
                )
                StatLine(
                    stringResource(R.string.habit_analysis_streak),
                    pluralDays(analysis.currentStreak),
                    highlight = analysis.currentStreak >= 3,
                )
                StatLine(stringResource(R.string.habit_analysis_best_streak), pluralDays(analysis.bestStreak))
            }
        }
        if (analysis.item.goalType == GoalType.MAXIMUM && analysis.overDays > 0) {
            LifeText(
                stringResource(R.string.habit_analysis_over_days, analysis.overDays),
                LifePlusType.caption,
                color = WarnColor,
            )
        }
        LifeText(stringResource(R.string.habit_analysis_missing_note), LifePlusType.caption, muted = true)
    }
}

@Composable
private fun CompletionRing(fraction: Float, tint: Color, label: String) {
    val colors = LocalLifePlusColors.current
    val motion = rememberMotionEnabled()
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        if (motion) sweep.animateTo(fraction, tween(900, easing = FastOutSlowInEasing)) else sweep.snapTo(fraction)
    }
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = colors.ink.copy(alpha = 0.10f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke),
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(tint.copy(alpha = 0.55f), tint, tint.copy(alpha = 0.55f))),
                startAngle = -90f,
                sweepAngle = 360f * sweep.value.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LifeText("${(fraction * 100).roundToInt()}%", LifePlusType.section)
            LifeText(label, LifePlusType.caption, muted = true)
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, highlight: Boolean = false) {
    val colors = LocalLifePlusColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LifeText(label, LifePlusType.caption, muted = true, modifier = Modifier.weight(1f))
        LifeText(value, LifePlusType.label, color = if (highlight) colors.positive else null)
    }
}

@Composable
private fun pluralDays(n: Int): String =
    stringResource(if (n == 1) R.string.habit_analysis_day_one else R.string.habit_analysis_days, n)

// ---------------------------------------------------------------- trend

@Composable
private fun TrendCard(analysis: HabitAnalysis, locale: Locale, modifier: Modifier = Modifier) {
    val tint = itemColor(analysis.item.colorKey)
    val points = remember(analysis, locale) { trendPoints(analysis, locale) }
    val goal = analysis.item.goal?.takeIf { analysis.hasGoal }?.toFloat()
    val goalLabel = goal?.let {
        stringResource(
            R.string.stats_goal_label,
            if (analysis.item.duration) formatMinutes(it.toDouble()) else formatMagnitude(it.toDouble(), analysis.item, locale),
        )
    }
    SectionCard(
        title = stringResource(
            if (analysis.range == AnalysisRange.QUARTER) R.string.habit_analysis_trend_weekly else R.string.habit_analysis_trend,
        ),
        icon = "stats",
        modifier = modifier,
        trailing = { TrendChip(analysis) },
    ) {
        AnimatedBarChart(points = points, color = tint, goal = goal, goalLabel = goalLabel)
    }
}

@Composable
private fun TrendChip(analysis: HabitAnalysis) {
    val pct = analysis.trendPercent
    val (text, color) = when (analysis.trend) {
        TrendLabel.IMPROVING -> "${arrow(pct)} ${pctLabel(pct)}" to LocalLifePlusColors.current.positive
        TrendLabel.DECLINING -> "${arrow(pct)} ${pctLabel(pct)}" to WarnColor
        TrendLabel.HIGHER, TrendLabel.LOWER -> "${arrow(pct)} ${pctLabel(pct)}" to LocalLifePlusColors.current.sun
        TrendLabel.STABLE -> stringResource(R.string.habit_analysis_trend_stable) to LocalLifePlusColors.current.sun
        TrendLabel.NOT_ENOUGH_DATA -> return
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        LifeText(text, LifePlusType.caption, color = color)
    }
}

private fun arrow(pct: Int?) = if ((pct ?: 0) >= 0) "↑" else "↓"
private fun pctLabel(pct: Int?) = pct?.let { "${kotlin.math.abs(it)}%" } ?: ""

private fun trendPoints(analysis: HabitAnalysis, locale: Locale): List<ChartPoint> {
    val weekly = analysis.range == AnalysisRange.QUARTER
    val points = if (weekly) bucketDayPoints(analysis.days, StatsPeriod.WEEK) else analysis.days
    val fmt = DateTimeFormatter.ofPattern(
        when {
            weekly -> "MMM d"
            analysis.range == AnalysisRange.WEEK -> "E"
            else -> "d"
        },
        locale,
    )
    return points.map { p ->
        ChartPoint(
            label = fmt.format(p.date),
            value = if (p.hasData) p.total.toFloat() else null,
            valueLabel = if (p.hasData) chartValue(p.total, analysis) else null,
        )
    }
}

private fun chartValue(value: Double, analysis: HabitAnalysis): String {
    if (analysis.item.duration) {
        val total = value.roundToInt().coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }
    return if (value >= 1000) "%.1fk".format(value / 1000) else if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value)
}

// ---------------------------------------------------------------- calendar

@Composable
private fun CalendarCard(analysis: HabitAnalysis, modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(analysis.item.colorKey)
    val locale = LocalAppLocale.current
    // Weeks start on Monday; pad the first row so columns line up with weekdays.
    val lead = analysis.from.dayOfWeek.value - 1
    val cells: List<com.health.lifeplus.domain.DayPoint?> = List(lead) { null } + analysis.days
    val good = tint
    val bad = WarnColor
    val empty = colors.ink.copy(alpha = 0.08f)
    val partial = tint.copy(alpha = 0.32f)
    fun fillFor(p: com.health.lifeplus.domain.DayPoint?): Color = when {
        p == null -> Color.Transparent
        !p.hasData -> empty
        !analysis.hasGoal -> good.copy(alpha = 0.75f)
        p.over -> bad.copy(alpha = 0.75f)
        p.met == true -> good
        // Logged but under 100 %: a light shade of the habit colour.
        else -> partial
    }
    SectionCard(stringResource(R.string.habit_analysis_calendar), "calendar", modifier) {
        if (analysis.days.size > 31) {
            QuarterHeatmap(cells, locale, ::fillFor)
        } else {
            MonthGrid(cells, locale, ::fillFor)
        }
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (analysis.hasGoal) {
                LegendDot(good, stringResource(R.string.habit_analysis_legend_met))
                LegendDot(partial, stringResource(R.string.habit_analysis_legend_missed))
                if (analysis.item.goalType != GoalType.MINIMUM) {
                    LegendDot(bad.copy(alpha = 0.75f), stringResource(R.string.habit_analysis_legend_over))
                }
            } else {
                LegendDot(good, stringResource(R.string.habit_analysis_legend_logged))
            }
            LegendDot(empty, stringResource(R.string.habit_analysis_legend_none))
        }
    }
}

/** 7 and 30 days: a month-style grid with the day number in each square. */
@Composable
private fun MonthGrid(
    cells: List<com.health.lifeplus.domain.DayPoint?>,
    locale: Locale,
    fillFor: (com.health.lifeplus.domain.DayPoint?) -> Color,
) {
    val colors = LocalLifePlusColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        DayOfWeek.entries.forEach { d ->
            LifeText(
                d.getDisplayName(TextStyle.NARROW, locale),
                LifePlusType.caption,
                muted = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
    cells.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0 until 7) {
                val p = week.getOrNull(i)
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(fillFor(p)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (p != null) {
                        LifeText(
                            p.date.dayOfMonth.toString(),
                            LifePlusType.caption,
                            color = if (p.hasData) Color.White else colors.muted,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 90 days: a compact heatmap — one column per week, one row per weekday — so three
 * months fit in a short card instead of a tall stack of squares.
 */
@Composable
private fun QuarterHeatmap(
    cells: List<com.health.lifeplus.domain.DayPoint?>,
    locale: Locale,
    fillFor: (com.health.lifeplus.domain.DayPoint?) -> Color,
) {
    val colors = LocalLifePlusColors.current
    val measurer = rememberTextMeasurer()
    val labelStyle = LifePlusType.caption.copy(color = colors.muted)
    val weeks = remember(cells) { cells.chunked(7) }
    val monthFmt = remember(locale) { DateTimeFormatter.ofPattern("MMM", locale) }
    val dayLabels = remember(locale) {
        listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
            .associate { (it.value - 1) to it.getDisplayName(TextStyle.SHORT, locale) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val labelW = 30.dp
        val headerH = 16.dp
        val gap = 3.dp
        val cols = weeks.size.coerceAtLeast(1)
        val cell = ((maxWidth - labelW - gap * (cols - 1)) / cols).coerceAtMost(26.dp)
        // Day numbers scale with the square so two digits always fit inside it.
        val numberStyle = LifePlusType.caption.copy(
            fontSize = with(density) { (cell * 0.44f).toSp() },
            lineHeight = with(density) { (cell * 0.5f).toSp() },
        )
        val height = headerH + cell * 7 + gap * 6
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val cellPx = with(density) { cell.toPx() }
            val gapPx = with(density) { gap.toPx() }
            val left = with(density) { labelW.toPx() }
            val top = with(density) { headerH.toPx() }
            val radius = CornerRadius(cellPx * 0.28f, cellPx * 0.28f)
            dayLabels.forEach { (row, text) ->
                val layout = measurer.measure(text, labelStyle)
                drawText(
                    layout,
                    topLeft = Offset(0f, top + row * (cellPx + gapPx) + (cellPx - layout.size.height) / 2f),
                )
            }
            var lastMonth = -1
            var lastLabelEnd = -1f
            weeks.forEachIndexed { col, week ->
                val x = left + col * (cellPx + gapPx)
                val firstDay = week.firstOrNull { it != null }
                if (firstDay != null && firstDay.date.monthValue != lastMonth) {
                    lastMonth = firstDay.date.monthValue
                    if (x >= lastLabelEnd) {
                        val layout = measurer.measure(monthFmt.format(firstDay.date), labelStyle)
                        drawText(layout, topLeft = Offset(x, 0f))
                        lastLabelEnd = x + layout.size.width + gapPx * 2
                    }
                }
                week.forEachIndexed { row, p ->
                    if (p != null) {
                        val y = top + row * (cellPx + gapPx)
                        drawRoundRect(
                            color = fillFor(p),
                            topLeft = Offset(x, y),
                            size = Size(cellPx, cellPx),
                            cornerRadius = radius,
                        )
                        val firstOfMonth = p.date.dayOfMonth == 1
                        val number = measurer.measure(
                            p.date.dayOfMonth.toString(),
                            numberStyle.copy(
                                color = if (p.hasData) Color.White else colors.ink.copy(alpha = 0.55f),
                                fontWeight = if (firstOfMonth) FontWeight.Bold else numberStyle.fontWeight,
                            ),
                        )
                        drawText(
                            number,
                            topLeft = Offset(
                                x + (cellPx - number.size.width) / 2f,
                                y + (cellPx - number.size.height) / 2f,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        LifeText(label, LifePlusType.caption, muted = true)
    }
}

// ---------------------------------------------------------------- time of day

@Composable
private fun TimeOfDayCard(analysis: HabitAnalysis, modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(analysis.item.colorKey)
    SectionCard(stringResource(R.string.habit_analysis_when), "clock", modifier) {
        if (analysis.timedSamples < 3) {
            LifeText(stringResource(R.string.habit_analysis_when_empty), LifePlusType.caption, muted = true)
            return@SectionCard
        }
        val max = (analysis.hourCounts.maxOrNull() ?: 1).coerceAtLeast(1)
        val motion = rememberMotionEnabled()
        val grow = remember { Animatable(if (motion) 0f else 1f) }
        LaunchedEffect(analysis.hourCounts.contentHashCode()) {
            if (motion) { grow.snapTo(0f); grow.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        }
        val peak = analysis.hourCounts.indices.maxBy { analysis.hourCounts[it] }
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val slot = size.width / 24f
            val barW = slot * 0.62f
            // Faint day/night bands behind the bars.
            Daypart.entries.forEach { part ->
                if (part == Daypart.MORNING || part == Daypart.EVENING) {
                    drawRect(
                        color = colors.ink.copy(alpha = 0.04f),
                        topLeft = Offset(part.startHour * slot, 0f),
                        size = Size((part.endHour - part.startHour) * slot, size.height),
                    )
                }
            }
            for (h in 0 until 24) {
                val v = analysis.hourCounts[h]
                val hBar = if (v == 0) 3.dp.toPx() else (size.height - 4.dp.toPx()) * v / max * grow.value
                val left = h * slot + (slot - barW) / 2f
                drawRoundRect(
                    brush = if (v == 0) {
                        Brush.verticalGradient(listOf(colors.ink.copy(alpha = 0.12f), colors.ink.copy(alpha = 0.12f)))
                    } else {
                        Brush.verticalGradient(
                            listOf(if (h == peak) colors.sun else tint, tint.copy(alpha = 0.45f)),
                            startY = size.height - hBar,
                            endY = size.height,
                        )
                    },
                    topLeft = Offset(left, size.height - hBar),
                    size = Size(barW, hBar),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12 AM", "6 AM", "12 PM", "6 PM", "12 AM").forEach {
                LifeText(it, LifePlusType.caption, muted = true)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            analysis.dayparts.filter { it.part != Daypart.NIGHT || it.count > 0 }.forEach { part ->
                val top = part.count > 0 && part == analysis.dayparts.maxBy { it.count }
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (top) tint.copy(alpha = 0.22f) else colors.ink.copy(alpha = 0.06f))
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LifeText("${(part.share * 100).roundToInt()}%", LifePlusType.label)
                    LifeText(analysis.daypartLabels[part.part].orEmpty().replaceFirstChar { it.uppercase() }, LifePlusType.caption, muted = true, maxLines = 1)
                }
            }
        }
        analysis.timing.yourPattern?.let {
            LifeText(it, LifePlusType.label, muted = true)
        }
    }
}

// ---------------------------------------------------------------- weekday

@Composable
private fun WeekdayCard(analysis: HabitAnalysis, locale: Locale, modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(analysis.item.colorKey)
    SectionCard(stringResource(R.string.habit_analysis_weekday), "calendar", modifier) {
        val values = analysis.weekdays.map { w ->
            if (analysis.hasGoal) w.completion else if (w.occurrences == 0) null else w.loggedDays.toFloat() / w.occurrences
        }
        val motion = rememberMotionEnabled()
        val grow = remember { Animatable(if (motion) 0f else 1f) }
        LaunchedEffect(values) {
            if (motion) { grow.snapTo(0f); grow.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        }
        Row(
            Modifier.fillMaxWidth().height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            analysis.weekdays.forEachIndexed { i, w ->
                val v = values[i]
                val best = analysis.bestWeekday?.day == w.day
                val weak = analysis.weakestWeekday?.day == w.day
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    LifeText(
                        v?.let { "${(it * 100).roundToInt()}%" } ?: "—",
                        LifePlusType.caption,
                        muted = !best,
                        color = if (best) colors.positive else null,
                    )
                    Canvas(Modifier.fillMaxWidth().height(82.dp).padding(top = 4.dp)) {
                        val barW = size.width * 0.7f
                        val left = (size.width - barW) / 2f
                        drawRoundRect(
                            color = colors.ink.copy(alpha = 0.08f),
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(barW / 2.5f, barW / 2.5f),
                        )
                        val f = (v ?: 0f).coerceIn(0f, 1f) * grow.value
                        if (f > 0f) {
                            val h = size.height * f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        if (best) colors.positive else if (weak) WarnColor.copy(alpha = 0.85f) else tint,
                                        tint.copy(alpha = 0.5f),
                                    ),
                                    startY = size.height - h,
                                    endY = size.height,
                                ),
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2.5f, barW / 2.5f),
                            )
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            analysis.weekdays.forEach {
                LifeText(
                    it.day.getDisplayName(TextStyle.SHORT, locale),
                    LifePlusType.caption,
                    muted = true,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
        }
        LifeText(
            stringResource(
                if (analysis.hasGoal) R.string.habit_analysis_weekday_goal else R.string.habit_analysis_weekday_logged,
            ),
            LifePlusType.caption,
            muted = true,
        )
    }
}

// ---------------------------------------------------------------- best time

@Composable
private fun BestTimeCard(
    analysis: HabitAnalysis,
    reminders: List<ReminderEntity>,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    SectionCard(stringResource(R.string.habit_analysis_best_time), "spark", modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.sun.copy(alpha = 0.16f))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandIcon("best_time", Modifier.size(40.dp))
            LifeText(
                analysis.timing.window,
                LifePlusType.label,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
        }
        LifeText(analysis.timing.why, LifePlusType.label, muted = true)
        val active = reminders.filter { it.enabled }
        LifeText(
            if (active.isEmpty()) {
                stringResource(R.string.habit_analysis_no_reminder)
            } else {
                stringResource(
                    R.string.habit_analysis_reminders,
                    active.joinToString(", ") { formatClock(LocalTime.of(it.hour, it.minute), locale) },
                )
            },
            LifePlusType.caption,
            color = if (active.isEmpty()) colors.muted else colors.positive,
        )
    }
}

// ---------------------------------------------------------------- good / not good

@Composable
private fun GuidanceCards(analysis: HabitAnalysis) {
    val colors = LocalLifePlusColors.current
    val limit = analysis.item.goalType == GoalType.MAXIMUM
    GuidanceList(
        title = stringResource(if (limit) R.string.habit_analysis_good_limit else R.string.habit_analysis_good_do),
        items = analysis.guidance.good,
        color = colors.positive,
        mark = "✓",
        modifier = Modifier.riseIn(7),
    )
    GuidanceList(
        title = stringResource(if (limit) R.string.habit_analysis_bad_limit else R.string.habit_analysis_bad_do),
        items = analysis.guidance.notGood,
        color = WarnColor,
        mark = "!",
        modifier = Modifier.riseIn(8),
    )
}

@Composable
private fun GuidanceList(title: String, items: List<String>, color: Color, mark: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LifeText(title, LifePlusType.section)
        items.forEach { text ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = 1.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LifeText(mark, LifePlusType.label, color = color)
                }
                LifeText(text, LifePlusType.label, modifier = Modifier.padding(start = 10.dp).weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------- health reference

/** The reference-document values for this habit (healthReference in the text database). */
@Composable
private fun ReferenceCard(reference: HabitReference, modifier: Modifier = Modifier) {
    val colors = LocalLifePlusColors.current
    SectionCard(stringResource(R.string.habit_analysis_reference), "note", modifier) {
        reference.recommended?.let {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.positive.copy(alpha = 0.16f))
                    .padding(12.dp),
            ) {
                LifeText(it, LifePlusType.label, color = colors.positive)
            }
        }
        reference.summary.forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = 7.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.sun),
                )
                LifeText(line, LifePlusType.label, modifier = Modifier.padding(start = 10.dp).weight(1f))
            }
        }
        if (reference.rows.isNotEmpty()) {
            if (reference.tableTitle.isNotBlank()) {
                LifeText(reference.tableTitle, LifePlusType.label, modifier = Modifier.padding(top = 4.dp))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.ink.copy(alpha = 0.05f)),
            ) {
                if (reference.columns.isNotEmpty()) {
                    ReferenceRow(reference.columns, header = true)
                }
                reference.rows.forEachIndexed { i, row ->
                    ReferenceRow(row, header = false, shaded = i % 2 == 0)
                }
            }
        }
        LifeText(reference.disclaimer, LifePlusType.caption, muted = true)
    }
}

@Composable
private fun ReferenceRow(cells: List<String>, header: Boolean, shaded: Boolean = false) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                when {
                    header -> colors.sun.copy(alpha = 0.18f)
                    shaded -> colors.ink.copy(alpha = 0.04f)
                    else -> Color.Transparent
                },
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cells.forEachIndexed { i, cell ->
            LifeText(
                cell,
                if (header) LifePlusType.caption else LifePlusType.caption,
                muted = !header && i > 0,
                modifier = Modifier.weight(if (i == 0) 1.2f else 1f),
            )
        }
    }
}

// ---------------------------------------------------------------- notes

@Composable
private fun NotesCard(notes: List<AnalysisNote>) {
    if (notes.isEmpty()) return
    SectionCard(stringResource(R.string.habit_analysis_insights), "leaf", Modifier.riseIn(10)) {
        notes.forEach { note ->
            val color = toneColor(note.tone)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(color.copy(alpha = 0.10f))
                    .padding(12.dp),
            ) {
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    LifeText(note.title, LifePlusType.label)
                    LifeText(note.body, LifePlusType.caption, muted = true)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- shared

@Composable
private fun SectionCard(
    title: String,
    icon: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(icon, Modifier.size(22.dp))
            LifeText(title, LifePlusType.section, modifier = Modifier.padding(start = 8.dp).weight(1f))
            trailing()
        }
        content()
    }
}

@Composable
private fun toneColor(tone: InsightTone): Color = when (tone) {
    InsightTone.POSITIVE -> LocalLifePlusColors.current.positive
    InsightTone.CAUTION -> WarnColor
    InsightTone.NEUTRAL -> LocalLifePlusColors.current.sun
}

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
