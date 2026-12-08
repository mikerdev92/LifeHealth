package com.health.lifeplus.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.CatalogHabit
import com.health.lifeplus.domain.categoryDisplayTitle
import com.health.lifeplus.domain.groupByTrackingCategory
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HabitsScreen(
    onEditItem: (Long) -> Unit = {},
    viewModel: HabitsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = DashboardBarClearance),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(stringResource(R.string.add_habits), LifePlusType.title)
            LifeText(
                stringResource(R.string.habits_manage_body),
                LifePlusType.body,
                muted = true,
            )
            if (state.loading) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .glassSurface(22.dp)
                        .padding(22.dp),
                ) {
                    LifeText(stringResource(R.string.loading_today), LifePlusType.body, muted = true)
                }
            } else {
                groupByTrackingCategory(state.habits) { it.category }.forEach { (category, habits) ->
                    HabitCategoryCard(
                        category = category,
                        habits = habits,
                        onToggle = viewModel::setEnabled,
                        onEdit = onEditItem,
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitCategoryCard(
    category: String,
    habits: List<CatalogHabit>,
    onToggle: (Long, Boolean) -> Unit,
    onEdit: (Long) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LifeText(
            categoryDisplayTitle(category),
            LifePlusType.section,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        habits.forEach { habit ->
            HabitToggleRow(habit = habit, onToggle = onToggle, onEdit = onEdit)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitToggleRow(
    habit: CatalogHabit,
    onToggle: (Long, Boolean) -> Unit,
    onEdit: (Long) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val tint = itemColor(habit.colorKey)
    val description = stringResource(
        if (habit.enabled) R.string.habit_disable else R.string.habit_enable,
        habit.title,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                role = Role.Switch,
                onClick = { onToggle(habit.id, !habit.enabled) },
                onLongClick = { onEdit(habit.id) },
            )
            .semantics { contentDescription = description }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HabitOrb(iconKey = habit.iconKey, tint = tint, diameter = 36.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            LifeText(habit.title, LifePlusType.label)
            LifeText(
                stringResource(if (habit.enabled) R.string.habit_on_today else R.string.habit_off_today),
                LifePlusType.caption,
                muted = true,
            )
        }
        HabitSwitch(on = habit.enabled, tint = tint)
    }
}

@Composable
private fun HabitSwitch(on: Boolean, tint: androidx.compose.ui.graphics.Color) {
    val colors = LocalLifePlusColors.current
    val track = if (on) tint.copy(alpha = 0.35f) else colors.track
    val thumb = if (on) tint else colors.muted.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(track)
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(thumb),
        )
    }
}
