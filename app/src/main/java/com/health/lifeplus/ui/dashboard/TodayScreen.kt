package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.artPainter
import com.health.lifeplus.ui.components.UiImages
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import com.health.lifeplus.data.text.LocalAppLocale
import com.health.lifeplus.ui.components.loopFloat
import com.health.lifeplus.ui.components.OnScreen
import com.health.lifeplus.ui.components.liquidGlass
import com.health.lifeplus.ui.components.RingFlame
import androidx.compose.ui.graphics.lerp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.health.lifeplus.R
import com.health.lifeplus.domain.GoalPaceStatus
import com.health.lifeplus.domain.PresentedEntry
import com.health.lifeplus.domain.PresentedFeature
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.domain.TotalGoalsOverview
import com.health.lifeplus.domain.analyzeTotalGoals
import com.health.lifeplus.domain.categoryDisplayTitle
import com.health.lifeplus.domain.formatLiveLine
import com.health.lifeplus.domain.formatMinutes
import com.health.lifeplus.domain.groupByTrackingCategory
import com.health.lifeplus.ui.components.AnimatedProgressBar
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.CountUpText
import com.health.lifeplus.ui.components.DashboardIconButton
import com.health.lifeplus.ui.components.GlowProgressRing
import com.health.lifeplus.ui.components.Glyph
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.GlossyButtonSurface
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.glossyButtonInk
import com.health.lifeplus.ui.components.progressMode
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.components.rememberSyncedProgress
import com.health.lifeplus.ui.components.riseIn
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
import com.health.lifeplus.ui.theme.itemColor
import com.health.lifeplus.ui.theme.labelAccent
import com.health.lifeplus.ui.theme.readableMuted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal val DashboardBarClearance = 132.dp

@Composable
fun TodayScreen(
    state: TodayUiState,
    onEvent: (TodayEvent) -> Unit,
    onOpenMe: () -> Unit,
    phoneAccessViewModel: PhoneAccessPromptViewModel = hiltViewModel(),
) {
    val scroll = rememberScrollState()
    val phoneAccess by phoneAccessViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val iconKeys = remember(state.items) { state.items.map { it.iconKey }.distinct() }
    LaunchedEffect(iconKeys) { UiImages.warm(context, iconKeys) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DashboardHeader(onOpenMe)
            OnScreen(eager = true, placeholderHeight = 72.dp) { DateStrip(state, onEvent) }
            if (!state.loading) {
                OnScreen(eager = true, placeholderHeight = 200.dp) {
                    TotalGoalsCard(
                        items = state.items,
                        selectedDate = state.selectedDate,
                    )
                }
            }
            SessionConfirmBanner(state, onEvent)
            state.sessionMessage?.let {
                LifeText(
                    stringResource(R.string.session_overlap_error),
                    LifePlusType.body,
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(16.dp)
                        .padding(12.dp),
                )
            }
            if (state.loading) {
                LoadingCard()
            } else {
                // Each part below is built when it scrolls near the screen and drawn only while visible.
                OnScreen(eager = true) { ItemCard(state, onEvent, phoneAccess.access) }
                OnScreen(placeholderHeight = 220.dp) {
                    val goals = remember(state.items) { state.items.filter { it.hasGoal } }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        OverviewHeader()
                        RingRow(
                            items = goals,
                            selectedDate = state.selectedDate,
                        )
                    }
                }
                OnScreen { SummaryRow(state) }
                state.steps?.let { OnScreen { StepsCard(it, state.selectedDate) } }
                state.sleep?.let { OnScreen { SleepCard(it, state.selectedDate) } }
                OnScreen(placeholderHeight = 240.dp) { TimelineCard(state, onEvent) }
                OnScreen { NotesCard(state, onEvent) }
            }
        }
    }
}

@Composable
private fun DashboardHeader(onOpenMe: () -> Unit) {
    LifePlusPageHeader(
        title = stringResource(R.string.app_name),
        subtitle = stringResource(R.string.tagline),
        onOpenSettings = onOpenMe,
    )
}

/** Shared top bar: brand logo, page title/subtitle, optional settings. */
@Composable
fun LifePlusPageHeader(
    title: String,
    subtitle: String,
    onOpenSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val settingsDescription = stringResource(R.string.open_settings)
    // Built and drawn only while on screen, like every other part of the page.
    OnScreen(modifier, eager = true, placeholderHeight = 64.dp) {
        Row(Modifier.riseIn(0), verticalAlignment = Alignment.CenterVertically) {
            ShiningSproutLogo(Modifier.size(58.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                FancyPageTitle(title, modifier = Modifier.semantics { heading() })
                LifeText(subtitle, LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 2.dp))
            }
            if (onOpenSettings != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenSettings,
                        )
                        .semantics { contentDescription = settingsDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    BrandIcon("settings_nav", Modifier.size(24.dp), contentDescription = null)
                }
            }
            if (onBack != null) {
                PageBackIcon(onBack)
            }
        }
    }
}

@Composable
fun PageBackIcon(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    val label = stringResource(R.string.back)
    Box(
        modifier
            .size(40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBack,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(colors.ink),
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun SessionConfirmBanner(state: TodayUiState, onEvent: (TodayEvent) -> Unit) {
    val confirm = state.sessionConfirms.firstOrNull() ?: return
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(18.dp)
            .padding(12.dp),
    ) {
        LifeText(
            stringResource(R.string.session_confirm_title, confirm.itemTitle),
            LifePlusType.section,
        )
        LifeText(
            stringResource(R.string.session_confirm_body),
            LifePlusType.caption,
            muted = true,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactChip(
                label = stringResource(R.string.session_confirm_accept),
                filled = true,
                onClick = { onEvent(TodayEvent.ConfirmSession(confirm.sessionId, true)) },
            )
            CompactChip(
                label = stringResource(R.string.session_confirm_reject),
                filled = false,
                onClick = { onEvent(TodayEvent.ConfirmSession(confirm.sessionId, false)) },
            )
        }
    }
}

@Composable
private fun DateStrip(state: TodayUiState, onEvent: (TodayEvent) -> Unit) {
    val locale = LocalAppLocale.current
    val formatted = remember(state.selectedDate, locale) {
        DateTimeFormatter.ofPattern("MMM d (EEE)", locale).format(state.selectedDate)
    }
    val label = when {
        state.isToday -> stringResource(R.string.date_today, formatted)
        state.isYesterday -> stringResource(R.string.date_yesterday, formatted)
        else -> formatted
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val jumpToday = stringResource(R.string.jump_today)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(24.dp)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DayArrow(
            forward = false,
            enabled = true,
            mirror = rtl,
            description = stringResource(R.string.previous_day),
            onClick = { onEvent(TodayEvent.PreviousDay) },
        )
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onEvent(TodayEvent.JumpToToday) }
                .semantics { contentDescription = jumpToday }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandIcon("calendar", Modifier.size(22.dp))
            LifeText(label, LifePlusType.label, modifier = Modifier.padding(start = 8.dp))
        }
        DayArrow(
            forward = true,
            enabled = !state.isToday,
            mirror = rtl,
            description = stringResource(if (state.isToday) R.string.next_day_unavailable else R.string.next_day),
            onClick = { onEvent(TodayEvent.NextDay) },
        )
    }
}

@Composable
private fun DayArrow(
    forward: Boolean,
    enabled: Boolean,
    mirror: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val rotation = when {
        forward && !mirror -> 180f
        !forward && mirror -> 180f
        else -> 0f
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = description
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(
            "chevron",
            if (enabled) colors.ink else colors.muted.copy(alpha = 0.4f),
            Modifier.size(18.dp).rotate(rotation),
        )
    }
}

@Composable
private fun LoadingCard() {
    Box(Modifier.fillMaxWidth().glassSurface(24.dp).padding(22.dp)) {
        LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
    }
}

@Composable
private fun TotalGoalsCard(
    items: List<PresentedItem>,
    selectedDate: LocalDate,
) {
    val overview = remember(items) { analyzeTotalGoals(items) }
    val statusColor = goalPaceColor(overview.status)
    val tip = totalGoalsTip(overview)
    val statusLabel = when (overview.status) {
        GoalPaceStatus.Critical -> stringResource(R.string.total_goals_status_critical)
        GoalPaceStatus.Behind -> stringResource(R.string.total_goals_status_behind)
        GoalPaceStatus.OnTrack -> stringResource(R.string.total_goals_status_on_track)
        GoalPaceStatus.Complete -> stringResource(R.string.total_goals_status_complete)
        GoalPaceStatus.Empty -> stringResource(R.string.no_data)
    }
    val a11y = stringResource(R.string.total_goals_a11y, overview.percent, tip)
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .semantics { contentDescription = a11y }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlowProgressRing(
            fraction = if (overview.status == GoalPaceStatus.Empty) 0f else overview.percent / 100f,
            color = statusColor,
            centerAlpha = 0.5f,
            gradient = goalsRingGradient(),
            gradientAbsolute = true,
            plump = true,
            plumpKey = "total-goals|$selectedDate",
            modifier = Modifier.size(88.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (overview.status == GoalPaceStatus.Empty) {
                    LifeText("—", LifePlusType.section, color = statusColor)
                } else {
                    CountUpText(
                        target = overview.percent.toDouble(),
                        ready = true,
                        replayKey = "total-goals|$selectedDate|${overview.percent}",
                        style = LifePlusType.section,
                        color = statusColor,
                        format = { "${it.roundToInt()}%" },
                    )
                }
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = artPainter(R.drawable.ic_art_goals),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp),
                )
                LifeText(
                    stringResource(R.string.total_goals_title),
                    LifePlusType.section,
                    color = LocalLifePlusColors.current.ink,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            LifeText(
                statusLabel,
                LifePlusType.label,
                color = statusColor,
            )
            if (overview.totalCount > 0) {
                LifeText(
                    stringResource(
                        R.string.total_goals_met,
                        overview.metCount,
                        overview.totalCount,
                    ),
                    LifePlusType.caption,
                    color = LocalLifePlusColors.current.readableMuted(),
                )
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Top) {
                Image(
                    painter = artPainter(R.drawable.ic_art_star),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.padding(top = 1.dp).size(14.dp),
                )
                LifeText(
                    tip,
                    LifePlusType.caption,
                    color = statusColor,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** Red → amber → green along the full circle: the arc's tip shows how far today has come. */
@Composable
private fun goalsRingGradient(): List<Color> {
    val dark = LocalLifePlusColors.current.isDarkUi()
    return if (dark) {
        listOf(Color(0xFFFF6E6E), Color(0xFFFF9E57), Color(0xFFFFD36B), Color(0xFF9BE08A), Color(0xFF5FD3A0))
    } else {
        listOf(Color(0xFFD32F2F), Color(0xFFF57C00), Color(0xFFF9B233), Color(0xFF7CB342), Color(0xFF2E7D32))
    }
}

@Composable
private fun goalPaceColor(status: GoalPaceStatus): Color {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    return when (status) {
        GoalPaceStatus.Critical -> if (dark) Color(0xFFFF8A80) else Color(0xFFC62828)
        GoalPaceStatus.Behind -> if (dark) Color(0xFFFFB74D) else Color(0xFFE65100)
        GoalPaceStatus.OnTrack -> if (dark) Color(0xFF80CBC4) else Color(0xFF00796B)
        GoalPaceStatus.Complete -> if (dark) Color(0xFFA5D6A7) else Color(0xFF2E7D32)
        GoalPaceStatus.Empty -> colors.readableMuted()
    }
}

@Composable
private fun totalGoalsTip(overview: TotalGoalsOverview): String = when {
    overview.status == GoalPaceStatus.Empty ->
        stringResource(R.string.total_goals_empty)
    overview.status == GoalPaceStatus.Complete || overview.focusTitle == null ->
        stringResource(R.string.total_goals_complete)
    overview.focusKind == TotalGoalsOverview.FocusKind.CutBack ->
        stringResource(R.string.total_goals_cut_back, overview.focusTitle)
    else -> stringResource(
        R.string.total_goals_do_more,
        overview.focusTitle.orEmpty(),
        overview.focusPercent ?: 0,
    )
}

@Composable
private fun ItemCard(
    state: TodayUiState,
    onEvent: (TodayEvent) -> Unit,
    phoneAccess: PhoneAccessState,
) {
    val defaultItems = remember(state.items) { state.items.filter { it.hasGoal } }
    val groups = remember(defaultItems, state.categoryOrder) {
        groupByTrackingCategory(defaultItems, { it.category }, state.categoryOrder)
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
        modifier = Modifier.fillMaxWidth().glassSurface(26.dp).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryChip(
                label = stringResource(R.string.category_all),
                selected = selectedCategory == CATEGORY_ALL,
                onClick = { selectedCategory = CATEGORY_ALL },
            )
            groups.forEach { (key, _) ->
                CategoryChip(
                    label = categoryDisplayTitle(key),
                    selected = selectedCategory == key,
                    onClick = { selectedCategory = key },
                )
            }
        }
        var rowIndex = 0
        visibleGroups.forEach { (key, items) ->
            if (selectedCategory == CATEGORY_ALL) {
                LifeText(
                    categoryDisplayTitle(key),
                    LifePlusType.label,
                    color = LocalLifePlusColors.current.labelAccent(),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .semantics { heading() },
                )
            }
            items.forEach { item ->
                val index = rowIndex
                // Each row is built only near the screen; the first screenful at once.
                androidx.compose.runtime.key(item.id) {
                    OnScreen(eager = index < 6, placeholderHeight = 64.dp) {
                        ItemRow(item, state.selectedDate, index, onEvent, phoneAccess)
                    }
                }
                rowIndex += 1
            }
        }
        if (visibleGroups.isEmpty()) {
            LifeText(
                stringResource(R.string.category_empty),
                LifePlusType.body,
                muted = true,
            )
        }
    }
}

private const val CATEGORY_ALL = "all"

@Composable
private fun ItemRow(
    item: PresentedItem,
    selectedDate: LocalDate,
    index: Int,
    onEvent: (TodayEvent) -> Unit,
    phoneAccess: PhoneAccessState,
) {
    val tint = itemColor(item.colorKey)
    val alert = itemColor("coral")
    val value = item.valueText ?: stringResource(R.string.no_data)
    val rowDescription = stringResource(R.string.item_row, item.title, value)
    val customDescription = stringResource(R.string.log_custom, item.title)
    val locale = LocalAppLocale.current
    val progress = rememberSyncedProgress(
        replayKey = "${item.id}|$selectedDate",
        ready = item.hasData || item.hasGoal,
    )
    val mode = progressMode(
        aboveGoal = item.aboveGoal,
        met = item.met,
        total = item.total,
        goal = item.goalValue,
    )
    val motion = rememberMotionEnabled()
    val infinite = rememberInfiniteTransition(label = "iconPulse")
    val pulseAnim by infinite.loopFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "iconPulseScale",
        rest = 1f,
        // Only a habit over its goal shows the pulse: other rows run no frame loop at all
        // (before, every row animated an invisible pulse and redrew its icon each frame).
        enabled = item.aboveGoal && com.health.lifeplus.ui.components.rememberAmbientMotion(),
    )
    // Read inside graphicsLayer only: the pulse redraws the icon without recomposing the row.
    val overPulse = { if (item.aboveGoal && motion) pulseAnim else 1f }
    val iconDiameter = 56.dp
    val stepGap = 14.dp
    val stepDiameter = (iconDiameter - stepGap) / 2 * 1.25f
    val stepRowWidth = stepDiameter * 2 + stepGap
    Row(Modifier.riseIn(index + 1), verticalAlignment = Alignment.CenterVertically) {
        ItemBadge(
            iconKey = item.iconKey,
            tint = if (item.aboveGoal) alert else tint,
            diameter = iconDiameter,
            modifier = Modifier.graphicsLayer {
                val p = overPulse()
                scaleX = p
                scaleY = p
                alpha = if (item.aboveGoal) 0.82f + 0.18f * ((p - 0.92f) / 0.16f) else 1f
            },
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .semantics { contentDescription = rowDescription },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LifeText(item.title, LifePlusType.label, modifier = Modifier.weight(1f))
                if (item.autoTracked) {
                    val denied = phoneAccess.deniedFor(item.builtInKey)
                    LifeText(
                        stringResource(if (denied) R.string.not_allowed else R.string.auto_tracked),
                        LifePlusType.caption,
                        muted = true,
                        color = if (denied) itemColor("coral") else LocalLifePlusColors.current.muted,
                    )
                } else if (item.duration && selectedDate == LocalDate.now()) {
                    TimerTextButton(
                        active = item.sessionActive,
                        onClick = { onEvent(TodayEvent.ToggleSession(item.id)) },
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (item.autoTracked) {
                            Modifier
                        } else {
                            Modifier
                                .clickable { onEvent(TodayEvent.OpenQuickAdd(item.id)) }
                                .semantics { contentDescription = customDescription }
                        },
                    ),
            ) {
                if (item.hasData) {
                    LiveText(progress, style = LifePlusType.value) { intro ->
                        formatLiveLine(
                            shown = item.total * intro,
                            goal = item.goalValue,
                            hasGoal = item.hasGoal,
                            duration = item.duration,
                            grouped = item.grouped,
                            decimals = item.decimals,
                            unitLabel = item.unitLabel,
                            locale = locale,
                        )
                    }
                } else {
                    LifeText(
                        stringResource(R.string.no_data),
                        LifePlusType.value,
                        muted = true,
                    )
                }
                if (item.aboveGoal) {
                    Spacer(Modifier.weight(1f))
                    LifeText(
                        stringResource(R.string.above_goal),
                        LifePlusType.caption,
                        color = alert,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            if (item.hasGoal) {
                AnimatedProgressBar(
                    fraction = item.barFraction,
                    color = if (item.aboveGoal) alert else tint,
                    mode = mode,
                    fillProgress = progress,
                    replayKey = "${item.id}|$selectedDate",
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .fillMaxWidth(),
                )
            }
        }
        if (!item.autoTracked) {
            Row(
                modifier = Modifier.width(stepRowWidth),
                horizontalArrangement = Arrangement.spacedBy(stepGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepButton(
                    plus = false,
                    enabled = item.canDecrease,
                    description = stringResource(R.string.remove_step, item.stepText, item.title),
                    entranceDelayMillis = index * 30,
                    diameter = stepDiameter,
                    onClick = { onEvent(TodayEvent.Decrease(item.id)) },
                )
                StepButton(
                    plus = true,
                    enabled = item.canIncrease,
                    description = stringResource(R.string.add_step, item.stepText, item.title),
                    entranceDelayMillis = index * 30 + 40,
                    diameter = stepDiameter,
                    onClick = { onEvent(TodayEvent.Increase(item.id)) },
                )
            }
        }
    }
}

@Composable
private fun ItemBadge(
    iconKey: String,
    tint: Color,
    diameter: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    HabitOrb(iconKey = iconKey, tint = tint, diameter = diameter, modifier = modifier)
}

@Composable
private fun StepButton(
    plus: Boolean,
    enabled: Boolean,
    description: String,
    entranceDelayMillis: Int,
    onClick: () -> Unit,
    diameter: Dp = 22.dp,
) {
    DashboardIconButton(
        icon = painterResource(if (plus) R.drawable.ic_add else R.drawable.ic_remove),
        contentDescription = description,
        onClick = onClick,
        enabled = enabled,
        entranceDelayMillis = entranceDelayMillis,
        container = Color(0xFF3A261C),
        iconTint = if (plus) Color(0xFF3A261C) else Color.White,
        diameter = diameter,
        emphasis = plus,
        // Same burning gradient effect as the home widget's +/− buttons.
        fire = if (plus) com.health.lifeplus.ui.components.FireGlyphKind.PLUS else com.health.lifeplus.ui.components.FireGlyphKind.MINUS,
    )
}

/** Text that follows an entrance ([progress] 0→1): rewritten only when the wording changes. */
@Composable
private fun LiveText(
    progress: State<Float>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color? = null,
    write: (Double) -> String,
) {
    val currentWrite by rememberUpdatedState(write)
    val text by remember(progress) { derivedStateOf { currentWrite(progress.value.toDouble()) } }
    LifeText(text, style, modifier, color = color)
}

/** A plain goal bar; [intro] (0→1) is read while drawing, so the entrance only redraws it. */
@Composable
private fun GoalBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    intro: State<Float>? = null,
) {
    val track = LocalLifePlusColors.current.track
    val motion = rememberMotionEnabled()
    val target = fraction.coerceIn(0f, 1f)
    val shown = com.health.lifeplus.ui.components.rememberAnimatedFraction(target, enabled = animate && motion)
    Box(
        modifier
            .height(8.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }
            .drawBehind {
                val round = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(track, cornerRadius = round)
                val width = size.width * shown.value * (intro?.value ?: 1f)
                if (width <= 0f) return@drawBehind
                drawRoundRect(
                    Brush.horizontalGradient(
                        listOf(color.copy(alpha = 0.72f), color, Color.White.copy(alpha = 0.85f)),
                        endX = width,
                    ),
                    size = Size(width, size.height),
                    cornerRadius = round,
                )
            },
    )
}

@Composable
private fun OverviewHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrandIcon("stats", Modifier.size(22.dp))
        LifeText(
            stringResource(R.string.daily_overview),
            LifePlusType.section,
            modifier = Modifier.padding(start = 8.dp).semantics { heading() },
        )
    }
}

@Composable
private fun RingRow(
    items: List<PresentedItem>,
    selectedDate: LocalDate,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            OverviewRing(item, selectedDate)
        }
    }
}

@Composable
private fun OverviewRing(item: PresentedItem, selectedDate: LocalDate) {
    val tint = itemColor(item.colorKey)
    val label = when (item.builtInKey) {
        "water" -> stringResource(R.string.ring_hydration)
        "coffee" -> stringResource(R.string.ring_caffeine)
        else -> item.title
    }
    val percent = item.percent
    val spoken = if (percent == null) {
        stringResource(R.string.ring_empty, label)
    } else {
        stringResource(R.string.ring_percent, label, percent)
    }
    Column(
        modifier = Modifier.width(104.dp).semantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ringColor = if (item.aboveGoal) itemColor("coral") else tint
        GlowProgressRing(
            fraction = if (percent == null) 0f else item.barFraction,
            color = ringColor,
            centerAlpha = 0.55f,
            gradient = if (item.aboveGoal) {
                listOf(Color(0xFFFFB74D), Color(0xFFFF7043), Color(0xFFE53935))
            } else {
                listOf(lerp(tint, Color.White, 0.45f), tint)
            },
            plump = true,
            plumpKey = "ring-${item.id}|$selectedDate",
            flame = if (item.aboveGoal) RingFlame.Burning else RingFlame.Warm,
            strokeRatio = 0.07f,
            modifier = Modifier.size(100.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                HabitOrb(iconKey = item.iconKey, tint = tint, diameter = 38.dp)
                if (percent == null) {
                    LifeText("—", LifePlusType.label, color = LocalLifePlusColors.current.muted)
                } else {
                    CountUpText(
                        target = percent.toDouble(),
                        ready = true,
                        replayKey = "ring-${item.id}|$selectedDate",
                        style = LifePlusType.label,
                        color = LocalLifePlusColors.current.ink,
                        format = { "${it.roundToInt()}%" },
                    )
                }
            }
        }
        LifeText(label, LifePlusType.caption, muted = true, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun SummaryRow(state: TodayUiState) {
    if (state.water == null && state.coffee == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        state.water?.let { card ->
            SummaryCard(
                title = stringResource(R.string.hydration_summary),
                icon = "water",
                tint = itemColor("water"),
                feature = card,
                body = waterCopy(card),
                replayKey = "water|${state.selectedDate}",
                modifier = Modifier.weight(1f),
            )
        }
        state.coffee?.let { card ->
            SummaryCard(
                title = stringResource(R.string.caffeine_summary),
                icon = "coffee",
                tint = itemColor("coffee"),
                feature = card,
                body = coffeeCopy(card),
                replayKey = "coffee|${state.selectedDate}",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun waterCopy(card: PresentedFeature): String = when {
    !card.hasData -> stringResource(R.string.water_empty)
    card.met == true -> stringResource(R.string.water_met)
    card.percent != null -> stringResource(R.string.water_progress, card.percent)
    else -> stringResource(R.string.water_empty)
}

@Composable
private fun coffeeCopy(card: PresentedFeature): String = when {
    !card.hasData -> stringResource(R.string.coffee_empty)
    card.aboveGoal -> stringResource(R.string.coffee_above)
    else -> stringResource(R.string.coffee_within)
}

@Composable
private fun SummaryCard(
    title: String,
    icon: String,
    tint: Color,
    feature: PresentedFeature,
    body: String,
    replayKey: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .heightIn(min = 148.dp)
            .glassSurface(22.dp)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemBadge(icon, tint)
            LifeText(
                title,
                LifePlusType.caption,
                muted = true,
                modifier = Modifier.padding(start = 8.dp),
                maxLines = 2,
            )
        }
        if (feature.hasData) {
            CountUpText(
                target = feature.total,
                ready = true,
                replayKey = replayKey,
                style = LifePlusType.section.copy(fontSize = 20.sp),
                modifier = Modifier.padding(top = 12.dp),
                format = { shown ->
                    formatLiveLine(
                        shown = shown,
                        goal = feature.goalValue,
                        hasGoal = feature.goalValue != null,
                        duration = feature.duration,
                        grouped = feature.grouped,
                        decimals = feature.decimals,
                        unitLabel = feature.unitLabel,
                        locale = com.health.lifeplus.data.text.AppText.current.locale,
                    )
                },
            )
        } else {
            LifeText(
                stringResource(R.string.no_data),
                LifePlusType.section.copy(fontSize = 20.sp),
                muted = true,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        LifeText(body, LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun StepsCard(feature: PresentedFeature, selectedDate: LocalDate) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor("steps")
    val progress = rememberSyncedProgress(
        replayKey = "steps|$selectedDate",
        ready = feature.hasData,
    )
    val dark = colors.ink.red + colors.ink.green + colors.ink.blue > 2.1f
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemBadge("steps", tint, diameter = 52.dp)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                LifeText(
                    stringResource(R.string.steps_progress),
                    LifePlusType.caption,
                    muted = true,
                )
                if (feature.hasData) {
                    val locale = LocalAppLocale.current
                    LiveText(
                        progress,
                        style = LifePlusType.section.copy(fontSize = 22.sp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) { intro ->
                        formatLiveLine(
                            shown = feature.total * intro,
                            goal = null,
                            hasGoal = false,
                            duration = false,
                            grouped = true,
                            decimals = 0,
                            unitLabel = "steps",
                            locale = locale,
                        )
                    }
                } else {
                    LifeText(
                        stringResource(R.string.no_data),
                        LifePlusType.section.copy(fontSize = 22.sp),
                        muted = true,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                feature.goalText?.let { goal ->
                    LifeText(
                        stringResource(R.string.of_goal, goal),
                        LifePlusType.caption,
                        muted = true,
                    )
                }
            }
            GlowProgressRing(
                fraction = feature.barFraction,
                color = tint,
                animate = false,
                intro = progress,
                gradient = listOf(lerp(tint, Color.White, 0.55f), tint),
                halo = false,
                trackColor = colors.ink.copy(alpha = 0.12f),
                modifier = Modifier.size(76.dp),
            ) {
                if (feature.percent != null) {
                    LiveText(progress, style = LifePlusType.label, color = colors.ink) { intro ->
                        "${(feature.percent * intro).roundToInt()}%"
                    }
                }
            }
        }
        GoalBar(
            fraction = feature.barFraction,
            color = tint,
            animate = false,
            intro = progress,
            modifier = Modifier.padding(top = 14.dp).fillMaxWidth(),
        )
    }
}

@Composable
private fun SleepCard(feature: PresentedFeature, selectedDate: LocalDate) {
    val tint = itemColor("sleep")
    val colors = LocalLifePlusColors.current
    val shape = RoundedCornerShape(22.dp)
    val progress = rememberSyncedProgress(
        replayKey = "sleep|$selectedDate",
        ready = feature.hasData,
    )
    Box(
        Modifier
            .fillMaxWidth()
            .liquidGlass(shape),
    ) {
        // Same liquid glass as every other card: theme text colors, no photo or veil.
        val onPhoto = colors.ink
        val onPhotoMuted = colors.readableMuted()
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemBadge("sleep", tint)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    LifeText(
                        stringResource(R.string.sleep_summary),
                        LifePlusType.caption,
                        color = onPhotoMuted,
                    )
                    if (feature.hasData) {
                        LiveText(
                            progress,
                            style = LifePlusType.section.copy(fontSize = 22.sp),
                            color = onPhoto,
                            modifier = Modifier.padding(top = 2.dp),
                        ) { intro -> formatMinutes(feature.total * intro) }
                    } else {
                        LifeText(
                            stringResource(R.string.no_data),
                            LifePlusType.section.copy(fontSize = 22.sp),
                            color = onPhotoMuted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    feature.goalText?.let { goal ->
                        LifeText(
                            stringResource(R.string.of_goal, goal),
                            LifePlusType.caption,
                            color = onPhotoMuted,
                        )
                    }
                    if (feature.hasData && feature.met != null) {
                        LifeText(
                            stringResource(if (feature.met == true) R.string.sleep_good else R.string.sleep_below),
                            LifePlusType.caption,
                            color = if (feature.met == true) colors.positive else Color(0xFFFFC56A),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                GlowProgressRing(
                    fraction = feature.barFraction,
                    color = tint,
                    animate = false,
                    intro = progress,
                    gradient = listOf(lerp(tint, Color.White, 0.55f), tint),
                    halo = false,
                    trackColor = colors.ink.copy(alpha = 0.12f),
                    modifier = Modifier.size(76.dp),
                ) {
                    if (feature.percent != null) {
                        LiveText(progress, style = LifePlusType.label, color = colors.ink) { intro ->
                            "${(feature.percent * intro).roundToInt()}%"
                        }
                    }
                }
            }
            GoalBar(
                fraction = feature.barFraction,
                color = tint,
                animate = false,
                intro = progress,
                modifier = Modifier.padding(top = 14.dp).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TimelineCard(state: TodayUiState, onEvent: (TodayEvent) -> Unit) {
    var expanded by remember(state.selectedDate) { mutableStateOf(false) }
    val visible = if (expanded) state.timeline else state.timeline.take(4)
    val editDescription = stringResource(R.string.edit_entry)
    Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LifeText(
                stringResource(R.string.activity_timeline),
                LifePlusType.section,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (state.timeline.size > 4) {
                val label = stringResource(if (expanded) R.string.show_less else R.string.view_all)
                Box(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { expanded = !expanded }
                        .semantics { contentDescription = label }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LifeText(label, LifePlusType.label, color = LocalLifePlusColors.current.sun)
                }
            }
        }
        if (state.timeline.isEmpty()) {
            LifeText(
                stringResource(R.string.timeline_empty),
                LifePlusType.body,
                muted = true,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            visible.forEachIndexed { index, entry ->
                TimelineEvent(
                    entry = entry,
                    index = index,
                    showTop = index > 0,
                    showBottom = index < visible.lastIndex,
                    description = editDescription,
                    onClick = { onEvent(TodayEvent.OpenEditor(entry.id)) },
                )
            }
        }
    }
}

@Composable
private fun TimelineEvent(
    entry: PresentedEntry,
    index: Int,
    showTop: Boolean,
    showBottom: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val tint = itemColor(entry.colorKey)
    val rail = LocalLifePlusColors.current.sun.copy(alpha = 0.7f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .riseIn(index)
            .padding(top = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LifeText(
            entry.timeText,
            LifePlusType.caption,
            muted = true,
            modifier = Modifier.width(58.dp),
            maxLines = 2,
        )
        Box(
            Modifier
                .width(14.dp)
                .fillMaxHeight(),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2f
                val y = size.height / 2f
                val stroke = 2.dp.toPx()
                if (showTop) {
                    drawLine(rail, Offset(x, 0f), Offset(x, y), stroke, StrokeCap.Round)
                }
                if (showBottom) {
                    drawLine(rail, Offset(x, y), Offset(x, size.height), stroke, StrokeCap.Round)
                }
                drawCircle(tint, radius = 4.dp.toPx(), center = Offset(x, y))
                drawCircle(Color.White, radius = 1.6.dp.toPx(), center = Offset(x, y))
            }
        }
        ItemBadge(entry.iconKey, tint, 28.dp)
        LifeText(
            entry.headline,
            LifePlusType.caption,
            modifier = Modifier.padding(start = 8.dp).weight(1f),
            maxLines = 2,
        )
        LifeText(entry.detail, LifePlusType.caption, muted = true, maxLines = 2)
    }
}

@Composable
private fun NotesCard(state: TodayUiState, onEvent: (TodayEvent) -> Unit) {
    val colors = LocalLifePlusColors.current
    var editing by remember(state.selectedDate) { mutableStateOf(false) }
    var draft by remember(state.selectedDate) { mutableStateOf(state.noteText.orEmpty()) }
    BackHandler(enabled = editing) { editing = false }
    Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon("spark", Modifier.size(24.dp))
            LifeText(
                stringResource(R.string.habit_notes),
                LifePlusType.section,
                modifier = Modifier.padding(start = 8.dp).weight(1f).semantics { heading() },
            )
            val action = stringResource(if (state.noteText == null) R.string.add_note else R.string.edit_note)
            if (!editing) {
                NoteActionButton(
                    label = action,
                    onClick = {
                        draft = state.noteText.orEmpty()
                        editing = true
                    },
                )
            }
        }
        if (editing) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it.take(500) },
                textStyle = LifePlusType.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.sun),
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                    .background(colors.track)
                    .padding(12.dp),
                decorationBox = { inner ->
                    Box {
                        if (draft.isEmpty()) {
                            LifeText(stringResource(R.string.note_hint), LifePlusType.body, muted = true)
                        }
                        inner()
                    }
                },
            )
            Row(
                Modifier.padding(top = 10.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoteActionButton(
                    label = stringResource(R.string.cancel),
                    onClick = { editing = false },
                    soft = true,
                )
                NoteActionButton(
                    label = stringResource(R.string.save),
                    onClick = {
                        onEvent(TodayEvent.SaveNote(draft))
                        editing = false
                    },
                    emphasized = true,
                )
            }
        } else if (state.noteText != null) {
            LifeText(state.noteText, LifePlusType.body, modifier = Modifier.padding(top = 10.dp))
            state.noteStamp?.let { stamp ->
                LifeText(stamp, LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            LifeText(
                stringResource(R.string.note_empty),
                LifePlusType.body,
                muted = true,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun NoteActionButton(
    label: String,
    onClick: () -> Unit,
    soft: Boolean = false,
    emphasized: Boolean = false,
) {
    GlossyButtonSurface(
        onClick = onClick,
        filled = emphasized,
        compact = true,
        contentDescription = label,
    ) {
        LifeText(
            label,
            LifePlusType.label,
            color = if (soft && !emphasized) LocalLifePlusColors.current.muted else glossyButtonInk(emphasized),
        )
    }
}

@Composable
private fun TimerTextButton(
    active: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(if (active) R.string.session_stop_short else R.string.session_start_short)
    val description = stringResource(if (active) R.string.session_stop else R.string.session_start)
    GlossyButtonSurface(
        onClick = onClick,
        filled = active,
        compact = true,
        contentDescription = description,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
    ) {
        LifeText(label, LifePlusType.caption, color = glossyButtonInk(active))
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    GlossyButtonSurface(
        onClick = onClick,
        filled = selected,
        compact = true,
        contentDescription = label,
    ) {
        LifeText(
            label,
            LifePlusType.label,
            color = if (selected) glossyButtonInk(true) else LocalLifePlusColors.current.readableMuted(),
        )
    }
}

@Composable
internal fun CompactChip(
    label: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    GlossyButtonSurface(
        onClick = onClick,
        modifier = modifier,
        filled = filled,
        compact = compact,
        contentDescription = label,
    ) {
        LifeText(
            label,
            if (compact) LifePlusType.caption else LifePlusType.label,
            color = glossyButtonInk(filled),
            maxLines = 1,
        )
    }
}
