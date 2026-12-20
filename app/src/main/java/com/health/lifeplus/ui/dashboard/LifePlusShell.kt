package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.captureBackdrop
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.health.lifeplus.ui.theme.isDarkUi
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.BrandIcon
import com.health.lifeplus.ui.components.GoalCelebrateOverlay
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.ShiningQuickAddButton
import com.health.lifeplus.ui.components.SunsetSky
import com.health.lifeplus.ui.components.GlassBackdropHost
import com.health.lifeplus.ui.components.ProvideGlassBackdrop
import com.health.lifeplus.ui.components.liquidGlass
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.readableMuted

internal enum class ShellTab {
    Today,
    Stats,
    Insights,
    Me,
    Settings,
}

/** Compose Navigation routes for the bottom-bar tabs and habit detail. */
internal object ShellRoutes {
    const val TODAY = "today"
    const val STATS = "stats"
    const val INSIGHTS = "insights"
    const val ME = "me"
    private const val ARG_ITEM = "itemId"
    const val HABIT = "habit/{$ARG_ITEM}"
    /** Habit detail opened from Insights (keeps the Insights tab lit). */
    const val INSIGHTS_HABIT = "insights/habit/{$ARG_ITEM}"

    fun habit(itemId: Long) = "habit/$itemId"

    fun insightsHabit(itemId: Long) = "insights/habit/$itemId"

    fun habitId(entry: NavBackStackEntry): Long = entry.arguments?.getLong(ARG_ITEM) ?: 0L

    val habitArguments = listOf(navArgument(ARG_ITEM) { type = NavType.LongType })

    fun of(tab: ShellTab): String = when (tab) {
        ShellTab.Today -> TODAY
        ShellTab.Stats -> STATS
        ShellTab.Insights -> INSIGHTS
        ShellTab.Me -> ME
        ShellTab.Settings -> SettingsRoutes.HUB
    }

    /** Tab lit in the bottom bar for [route] (none on Settings pages). */
    fun tabFor(route: String?): ShellTab? = when {
        route == null || route == TODAY -> ShellTab.Today
        route == STATS || route == HABIT -> ShellTab.Stats
        route == INSIGHTS || route == INSIGHTS_HABIT -> ShellTab.Insights
        route == ME -> ShellTab.Me
        else -> null
    }
}

/**
 * Bottom-bar tab switch.
 * - Settings pages belong to no tab: they are closed first, so no tab saves them and a
 *   later tap on that tab never reopens Settings.
 * - Today always goes to the dashboard itself, dropping every page above it.
 * - Tapping the tab already shown goes back to that tab's first page.
 * - Another tab comes back with the pages it had (e.g. a habit page under Stats).
 */
internal fun NavController.selectShellTab(tab: ShellTab) {
    while (SettingsRoutes.isSettings(currentBackStackEntry?.destination?.route) && popBackStack()) Unit
    val route = ShellRoutes.of(tab)
    val shown = ShellRoutes.tabFor(currentBackStackEntry?.destination?.route)
    if (tab != ShellTab.Today && shown == tab) {
        popBackStack(route, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = tab != ShellTab.Today
    }
}

@Composable
fun LifePlusShell(
    todayViewModel: TodayViewModel = hiltViewModel(),
    celebrateViewModel: GoalCelebrateViewModel = hiltViewModel(),
    phoneAccessViewModel: PhoneAccessPromptViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selectedTab = ShellRoutes.tabFor(backStackEntry?.destination?.route)
    val state by todayViewModel.uiState.collectAsStateWithLifecycle()
    val celebrate by celebrateViewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = todayViewModel::onEvent
    val motion = rememberMotionEnabled()
    // Saved across a rotation or language change, but not while the lock screen replaces this.
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) todayViewModel.onShellOpened()
        opened = true
    }
    // Tabs keep one copy each on the back stack: Back from any tab returns to Today,
    // and Back on Today leaves the app.
    val selectTab: (ShellTab) -> Unit = { tab ->
        // Today always means the dashboard itself, on today's date, with sheets closed.
        if (tab == ShellTab.Today) onEvent(TodayEvent.JumpToToday)
        navController.selectShellTab(tab)
    }
    val openSettings: () -> Unit = {
        navController.navigate(SettingsRoutes.HUB) { launchSingleTop = true }
    }
    LaunchedEffect(state.loading, state.isToday, state.items, motion) {
        celebrateViewModel.considerToday(
            loading = state.loading,
            isToday = state.isToday,
            items = state.items,
            motion = motion,
        )
    }
    // Two glass layers: panels on a screen refract the sky; the bottom bar and overlays,
    // which float over the screen, refract the sky and the screen content together.
    val screenBackdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize().captureBackdrop(screenBackdrop),
            background = { SunsetSky(it) },
        ) {
            NavHost(
                navController = navController,
                startDestination = ShellRoutes.TODAY,
                modifier = Modifier.fillMaxSize(),
                // Instant switches, as before: no cross-fade work on every tab change.
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                composable(ShellRoutes.TODAY) {
                    TodayScreen(
                        state = state,
                        onEvent = onEvent,
                        onOpenMe = openSettings,
                        phoneAccessViewModel = phoneAccessViewModel,
                    )
                }
                composable(ShellRoutes.STATS) {
                    StatsScreen(
                        onOpenMe = openSettings,
                        onOpenHabit = { id -> navController.navigate(ShellRoutes.habit(id)) },
                        phoneAccessViewModel = phoneAccessViewModel,
                    )
                }
                composable(ShellRoutes.HABIT, arguments = ShellRoutes.habitArguments) { entry ->
                    HabitDetailScreen(
                        itemId = ShellRoutes.habitId(entry),
                        onBack = dropUnlessResumed { navController.popBackStack() },
                    )
                }
                composable(ShellRoutes.INSIGHTS) {
                    InsightsScreen(
                        onOpenMe = openSettings,
                        onOpenHabit = { id -> navController.navigate(ShellRoutes.insightsHabit(id)) },
                    )
                }
                composable(ShellRoutes.INSIGHTS_HABIT, arguments = ShellRoutes.habitArguments) { entry ->
                    HabitDetailScreen(
                        itemId = ShellRoutes.habitId(entry),
                        onBack = dropUnlessResumed { navController.popBackStack() },
                    )
                }
                composable(ShellRoutes.ME) { MeScreen(onOpenSettings = openSettings) }
                settingsDestinations(navController)
            }
        }
        ProvideGlassBackdrop(screenBackdrop) {
        LifeBottomBar(
            selected = selectedTab,
            onSelect = { next ->
                if (next != ShellTab.Today) onEvent(TodayEvent.DismissTransient)
                selectTab(next)
            },
            onQuickAdd = {
                // Keeps the day being viewed, so quick add logs to that day.
                navController.navigate(ShellRoutes.TODAY) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
                onEvent(TodayEvent.OpenQuickAdd(null))
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        )
        DashboardOverlays(state, onEvent)
        PhoneAccessPromptOverlay(phoneAccessViewModel)
        // Topmost: above phone prompt, quick-add, and bottom bar.
        GoalCelebrateOverlay(
            visible = celebrate.visible,
            goals = celebrate.goals,
            motion = motion,
            onDismiss = celebrateViewModel::dismiss,
        )
        }
    }
}

private val BarHeight = 60.dp
private val CenterButton = 54.dp
/** Gap between the center button and the curved notch edge below it. */
private val NotchGap = 6.dp
/** How far the button's center sits below the bar's top edge. */
private val CenterDrop = 14.dp
private val NotchRadius = CenterButton / 2 + NotchGap
/** Room above the bar for the part of the button that rises over it. */
private val TopRoom = CenterButton / 2 - CenterDrop + 2.dp
/** Small rounding where the notch meets the bar's top edge. */
private val NotchShoulder = 8.dp

/**
 * Rounded bar whose top edge dips in a round notch (cradle) under the center button,
 * so the bar's border runs below the button, never over it.
 */
private class NotchedBarShape(
    private val corner: Dp,
    private val barTop: Dp,
    private val notchRadius: Dp,
    private val notchCenterY: Dp,
    private val shoulder: Dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }
        val top = with(density) { barTop.toPx() }
        val nr = with(density) { notchRadius.toPx() }
        val cy = with(density) { notchCenterY.toPx() }
        val sh = with(density) { shoulder.toPx() }
        val cx = size.width / 2f
        val bar = Path().apply {
            addRoundRect(RoundRect(0f, top, size.width, size.height, CornerRadius(r, r)))
        }
        val notch = Path().apply {
            addOval(Rect(Offset(cx, cy), nr))
            // Soften the two shoulders: widen the cut just at the top edge.
            val dy = cy - top
            val half = kotlin.math.sqrt((nr * nr - dy * dy).coerceAtLeast(0f))
            moveTo(cx - half - sh, top - 1f)
            quadraticTo(cx - half, top, cx - half + sh * 0.2f, top + sh * 0.9f)
            lineTo(cx + half - sh * 0.2f, top + sh * 0.9f)
            quadraticTo(cx + half, top, cx + half + sh, top - 1f)
            close()
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, bar, notch))
    }
}

@Composable
private fun LifeBottomBar(
    selected: ShellTab?,
    onSelect: (ShellTab) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    val shape = remember {
        NotchedBarShape(
            corner = 24.dp,
            barTop = TopRoom,
            notchRadius = NotchRadius,
            notchCenterY = TopRoom + CenterDrop,
            shoulder = NotchShoulder,
        )
    }
    Box(modifier.height(BarHeight + TopRoom)) {
        // Bar body with a notch under the center button: one outline, one border.
        Box(
            Modifier
                .matchParentSize()
                .liquidGlass(shape),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(BarHeight)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabButton("home", stringResource(R.string.tab_today), selected == ShellTab.Today, Modifier.weight(1f)) {
                onSelect(ShellTab.Today)
            }
            TabButton("stats", stringResource(R.string.tab_stats), selected == ShellTab.Stats, Modifier.weight(1f)) {
                onSelect(ShellTab.Stats)
            }
            Spacer(Modifier.width(NotchRadius * 2 + 4.dp))
            TabButton("spark", stringResource(R.string.tab_insights), selected == ShellTab.Insights, Modifier.weight(1f)) {
                onSelect(ShellTab.Insights)
            }
            TabButton("me", stringResource(R.string.tab_me), selected == ShellTab.Me, Modifier.weight(1f)) {
                onSelect(ShellTab.Me)
            }
        }
        // Center button resting in the notch: one liquid glass disk, no ring around it.
        ShiningQuickAddButton(
            onClick = onQuickAdd,
            contentDescription = stringResource(R.string.quick_add),
            diameter = CenterButton,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = TopRoom + CenterDrop - CenterButton / 2),
        )
    }
}

@Composable
private fun TabButton(
    icon: String,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val tint = if (selected) colors.ink else colors.readableMuted()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val plump by animateFloatAsState(
        targetValue = if (hovered || pressed) 1.12f else if (selected) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tabPlump",
    )
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = plump
                scaleY = plump
            }
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                this.selected = selected
                contentDescription = label
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandIcon(
            key = icon,
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer { alpha = if (selected) 1f else 0.78f },
        )
        LifeText(
            label,
            if (selected) LifePlusType.value.copy(fontSize = 11.sp) else LifePlusType.caption.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = tint,
            maxLines = 1,
        )
    }
}
