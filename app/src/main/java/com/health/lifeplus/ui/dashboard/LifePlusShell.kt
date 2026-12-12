package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.captureBackdrop
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.GlassBackdropHost
import com.health.lifeplus.ui.components.ProvideGlassBackdrop
import com.health.lifeplus.ui.components.liquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.readableMuted

private enum class ShellTab {
    Today,
    Stats,
    Insights,
    Me,
    Settings,
}

@Composable
fun LifePlusShell(
    todayViewModel: TodayViewModel = hiltViewModel(),
    celebrateViewModel: GoalCelebrateViewModel = hiltViewModel(),
) {
    var tabName by rememberSaveable { mutableStateOf(ShellTab.Today.name) }
    val tab = ShellTab.valueOf(tabName)
    val state by todayViewModel.uiState.collectAsStateWithLifecycle()
    val celebrate by celebrateViewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = todayViewModel::onEvent
    val motion = rememberMotionEnabled()
    val openSettings: () -> Unit = {
        tabName = ShellTab.Settings.name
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
        when (tab) {
            ShellTab.Today -> TodayScreen(
                state = state,
                onEvent = onEvent,
                onOpenMe = openSettings,
            )
            ShellTab.Stats -> StatsScreen(onOpenMe = openSettings)
            ShellTab.Insights -> InsightsScreen(onOpenMe = openSettings)
            ShellTab.Me -> MeScreen(onOpenSettings = openSettings)
            ShellTab.Settings -> SettingsScreen()
        }
        }
        ProvideGlassBackdrop(screenBackdrop) {
        LifeBottomBar(
            selected = tab.takeUnless { it == ShellTab.Settings },
            onSelect = { next ->
                if (next != ShellTab.Today) onEvent(TodayEvent.DismissTransient)
                tabName = next.name
            },
            onQuickAdd = {
                tabName = ShellTab.Today.name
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
        PhoneAccessPromptOverlay()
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
