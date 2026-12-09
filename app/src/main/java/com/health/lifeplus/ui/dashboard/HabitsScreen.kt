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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.CatalogHabit
import com.health.lifeplus.domain.categoryDisplayTitle
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.item.ConfirmDialog
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor

@Composable
fun HabitsScreen(
    onEditItem: (Long) -> Unit = {},
    onAddHabit: (category: String) -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewModel: HabitsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showNewGroup by rememberSaveable { mutableStateOf(false) }
    var newGroupName by rememberSaveable { mutableStateOf("") }
    var confirmDeleteGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteHabit by rememberSaveable { mutableStateOf<CatalogHabit?>(null) }
    val categories = remember(state) { viewModel.categoriesFor(state) }
    val habitsByCategory = remember(state.habits) {
        state.habits.groupBy { it.category.lowercase() }
    }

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
            SettingsPageHeader(
                title = stringResource(R.string.add_habits),
                subtitle = stringResource(R.string.habits_manage_body),
                onBack = onBack,
            )
            CompactChip(
                label = stringResource(R.string.habit_new_group),
                filled = true,
                onClick = { showNewGroup = true },
                compact = true,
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
                categories.forEach { category ->
                    HabitCategoryCard(
                        category = category,
                        habits = habitsByCategory[category].orEmpty(),
                        canDeleteGroup = viewModel.canDeleteGroup(category, state),
                        onAddHabit = { onAddHabit(category) },
                        onEdit = onEditItem,
                        onDeleteGroup = { confirmDeleteGroup = category },
                        onDeleteHabit = { confirmDeleteHabit = it },
                    )
                }
            }
        }

        if (showNewGroup) {
            NewGroupDialog(
                name = newGroupName,
                onName = { newGroupName = it.take(40) },
                onDismiss = {
                    showNewGroup = false
                    newGroupName = ""
                },
                onCreate = {
                    val trimmed = newGroupName.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.addHabitGroup(trimmed)
                        showNewGroup = false
                        newGroupName = ""
                    }
                },
            )
        }

        confirmDeleteGroup?.let { category ->
            ConfirmDialog(
                title = stringResource(R.string.habit_group_delete_confirm_title),
                body = stringResource(
                    R.string.habit_group_delete_confirm_body,
                    categoryDisplayTitle(category),
                ),
                onDismiss = { confirmDeleteGroup = null },
                onConfirm = {
                    val key = category
                    confirmDeleteGroup = null
                    viewModel.deleteHabitGroup(key)
                },
            )
        }

        confirmDeleteHabit?.let { habit ->
            ConfirmDialog(
                title = stringResource(R.string.habit_delete_confirm_title),
                body = stringResource(R.string.habit_delete_confirm_named, habit.title),
                onDismiss = { confirmDeleteHabit = null },
                onConfirm = {
                    val id = habit.id
                    confirmDeleteHabit = null
                    viewModel.deleteHabit(id)
                },
            )
        }
    }
}

@Composable
private fun HabitCategoryCard(
    category: String,
    habits: List<CatalogHabit>,
    canDeleteGroup: Boolean,
    onAddHabit: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleteGroup: () -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(22.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LifeText(
                categoryDisplayTitle(category),
                LifePlusType.section,
                modifier = Modifier.weight(1f),
            )
            CompactChip(
                label = stringResource(R.string.habit_add),
                filled = false,
                onClick = onAddHabit,
                compact = true,
            )
            if (canDeleteGroup) {
                CompactChip(
                    label = stringResource(R.string.habit_group_delete),
                    filled = false,
                    onClick = onDeleteGroup,
                    compact = true,
                )
            }
        }
        if (habits.isEmpty()) {
            LifeText(
                stringResource(R.string.habit_group_empty),
                LifePlusType.caption,
                muted = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            habits.forEach { habit ->
                HabitEditRow(
                    habit = habit,
                    onEdit = onEdit,
                    onDelete = if (habit.builtInKey == null) {
                        { onDeleteHabit(habit) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun HabitEditRow(
    habit: CatalogHabit,
    onEdit: (Long) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val tint = itemColor(habit.colorKey)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onEdit(habit.id) }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HabitOrb(iconKey = habit.iconKey, tint = tint, diameter = 32.dp)
        Column(Modifier.padding(start = 6.dp).weight(1f)) {
            LifeText(habit.title, LifePlusType.label)
            LifeText(
                stringResource(
                    when {
                        habit.enabled -> R.string.habit_on_today
                        habit.goal != null -> R.string.habit_ready
                        else -> R.string.habit_needs_goal
                    },
                ),
                LifePlusType.caption,
                muted = true,
            )
        }
        CompactChip(
            label = stringResource(R.string.profile_edit),
            filled = false,
            onClick = { onEdit(habit.id) },
            compact = true,
        )
        if (onDelete != null) {
            CompactChip(
                label = stringResource(R.string.habit_delete_short),
                filled = false,
                onClick = onDelete,
                compact = true,
            )
        }
    }
}

@Composable
private fun NewGroupDialog(
    name: String,
    onName: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.glass.copy(alpha = 0.98f))
                .clickable(onClick = {})
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(stringResource(R.string.habit_new_group_title), LifePlusType.section)
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                BasicTextField(
                    value = name,
                    onValueChange = onName,
                    singleLine = true,
                    textStyle = LifePlusType.body.copy(color = colors.ink),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) {
                                LifeText(
                                    stringResource(R.string.habit_group_name_hint),
                                    LifePlusType.body,
                                    muted = true,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactChip(
                    label = stringResource(R.string.cancel),
                    filled = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                CompactChip(
                    label = stringResource(R.string.save),
                    filled = true,
                    onClick = onCreate,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
        }
    }
}
