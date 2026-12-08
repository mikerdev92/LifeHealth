package com.health.lifeplus.ui.dashboard

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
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
import com.health.lifeplus.ui.components.DashboardIconButton
import com.health.lifeplus.ui.components.GoalCelebrateOverlay
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.SunsetSky
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.components.rememberMotionEnabled
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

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
    Box(Modifier.fillMaxSize()) {
        SunsetSky(Modifier.fillMaxSize())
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
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 10.dp),
        )
        DashboardOverlays(state, onEvent)
        PhoneAccessPromptOverlay()
        // Topmost: above phone prompt, quick-add, and bottom bar.
        GoalCelebrateOverlay(
            visible = celebrate.visible,
            goals = celebrate.goals,
            motion = motion,
        )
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
    Row(
        modifier = modifier
            .height(72.dp)
            .glassSurface(28.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        val quickAddLabel = stringResource(R.string.quick_add)
        TabButton("home", stringResource(R.string.tab_today), selected == ShellTab.Today) {
            onSelect(ShellTab.Today)
        }
        TabButton("stats", stringResource(R.string.tab_stats), selected == ShellTab.Stats) {
            onSelect(ShellTab.Stats)
        }
        DashboardIconButton(
            icon = painterResource(R.drawable.ic_art_plus),
            contentDescription = quickAddLabel,
            onClick = onQuickAdd,
            container = colors.sun,
            iconTint = colors.onSun,
            diameter = 58.dp,
            artwork = true,
        )
        TabButton("spark", stringResource(R.string.tab_insights), selected == ShellTab.Insights) {
            onSelect(ShellTab.Insights)
        }
        TabButton("person", stringResource(R.string.tab_me), selected == ShellTab.Me) {
            onSelect(ShellTab.Me)
        }
    }
}

@Composable
private fun TabButton(
    icon: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val tint = if (selected) colors.sun else colors.muted
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val plump by animateFloatAsState(
        targetValue = if (hovered || pressed) 1.16f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tabPlump",
    )
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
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
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandIcon(
            key = icon,
            modifier = Modifier.size(if (selected) 30.dp else 26.dp),
        )
        LifeText(label, LifePlusType.caption, color = tint, maxLines = 1)
    }
}
