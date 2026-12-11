package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.liquidGlass
import com.health.lifeplus.ui.components.popupCard
import com.health.lifeplus.ui.components.popupScrim
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.CatalogHabit
import com.health.lifeplus.domain.categoryDisplayTitle
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.ReorderViewport
import com.health.lifeplus.ui.components.rememberReorderState
import com.health.lifeplus.ui.components.rememberReorderViewport
import com.health.lifeplus.ui.components.reorderHandle
import com.health.lifeplus.ui.components.reorderItem
import com.health.lifeplus.ui.components.reorderViewport
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.OnScreen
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

    val scrollState = rememberScrollState()
    val viewport = rememberReorderViewport(scrollState)

    Box(
        Modifier
            .fillMaxSize()
            .reorderViewport(viewport, bottomInset = DashboardBarClearance),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(scrollState)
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
                DraggableCategoryList(
                    categories = categories,
                    habitsByCategory = habitsByCategory,
                    viewport = viewport,
                    canDeleteGroup = { viewModel.canDeleteGroup(it, state) },
                    onAddHabit = onAddHabit,
                    onEdit = onEditItem,
                    onDeleteGroup = { confirmDeleteGroup = it },
                    onDeleteHabit = { confirmDeleteHabit = it },
                    onReorderGroups = viewModel::reorderGroups,
                    onReorderHabits = viewModel::reorderHabits,
                )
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
                body = stringResource(R.string.habit_delete_confirm_named, com.health.lifeplus.domain.Labels.habitTitle(habit.builtInKey, habit.title)),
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
private fun DraggableCategoryList(
    categories: List<String>,
    habitsByCategory: Map<String, List<CatalogHabit>>,
    viewport: ReorderViewport,
    canDeleteGroup: (String) -> Boolean,
    onAddHabit: (String) -> Unit,
    onEdit: (Long) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
    onReorderGroups: (List<String>) -> Unit,
    onReorderHabits: (List<Long>) -> Unit,
) {
    val highlight = LocalLifePlusColors.current.sun
    val state = rememberReorderState(
        source = categories,
        spacing = 12.dp,
        viewport = viewport,
        onCommit = onReorderGroups,
    )
    state.displayed(categories).forEachIndexed { index, category ->
        key(category) {
            // Groups off screen are not built; the drag position lives on the outer box so a
            // group keeps its place (and height) in the list while it is not drawn.
            OnScreen(
                modifier = Modifier.reorderItem(state, category, corner = 22.dp, highlight = highlight),
                placeholderHeight = (110 + 56 * habitsByCategory[category].orEmpty().size).dp,
                eager = index < 3 || state.draggingKey == category,
            ) {
                HabitCategoryCard(
                    category = category,
                    habits = habitsByCategory[category].orEmpty(),
                    canDeleteGroup = canDeleteGroup(category),
                    dragging = state.draggingKey == category,
                    viewport = viewport,
                    itemModifier = Modifier,
                    handleModifier = Modifier.reorderHandle(state, category),
                    onAddHabit = { onAddHabit(category) },
                    onEdit = onEdit,
                    onDeleteGroup = { onDeleteGroup(category) },
                    onDeleteHabit = onDeleteHabit,
                    onReorderHabits = onReorderHabits,
                )
            }
        }
    }
}

@Composable
private fun HabitCategoryCard(
    category: String,
    habits: List<CatalogHabit>,
    canDeleteGroup: Boolean,
    dragging: Boolean,
    viewport: ReorderViewport,
    itemModifier: Modifier,
    handleModifier: Modifier,
    onAddHabit: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleteGroup: () -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
    onReorderHabits: (List<Long>) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(itemModifier)
            .glassSurface(22.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DragHandle(handleModifier, active = dragging)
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
            DraggableHabitList(
                habits = habits,
                viewport = viewport,
                onEdit = onEdit,
                onDeleteHabit = onDeleteHabit,
                onReorder = onReorderHabits,
            )
        }
    }
}

@Composable
private fun DraggableHabitList(
    habits: List<CatalogHabit>,
    viewport: ReorderViewport,
    onEdit: (Long) -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val ids = remember(habits) { habits.map { it.id } }
    val byId = remember(habits) { habits.associateBy { it.id } }
    val highlight = LocalLifePlusColors.current.sun
    val state = rememberReorderState(
        source = ids,
        spacing = 4.dp,
        viewport = viewport,
        onCommit = onReorder,
    )
    state.displayed(ids).forEach { id ->
        val habit = byId[id] ?: return@forEach
        key(id) {
            HabitEditRow(
                habit = habit,
                dragging = state.draggingKey == id,
                itemModifier = Modifier.reorderItem(state, id, corner = 14.dp, highlight = highlight),
                handleModifier = Modifier.reorderHandle(state, id),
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

@Composable
private fun HabitEditRow(
    habit: CatalogHabit,
    dragging: Boolean,
    itemModifier: Modifier,
    handleModifier: Modifier,
    onEdit: (Long) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val tint = itemColor(habit.colorKey)
    val colors = LocalLifePlusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(itemModifier)
            .clip(RoundedCornerShape(14.dp))
            .background(if (dragging) colors.glass.copy(alpha = 0.95f) else Color.Transparent)
            .clickable { onEdit(habit.id) }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DragHandle(handleModifier, active = dragging)
        HabitOrb(iconKey = habit.iconKey, tint = tint, diameter = 32.dp)
        Column(Modifier.padding(start = 6.dp).weight(1f)) {
            LifeText(com.health.lifeplus.domain.Labels.habitTitle(habit.builtInKey, habit.title), LifePlusType.label)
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
private fun DragHandle(modifier: Modifier = Modifier, active: Boolean = false) {
    val colors = LocalLifePlusColors.current
    val color = if (active) colors.sun else colors.muted
    // Wide, tall touch area so the grip is easy to catch; dots stay small.
    Canvas(modifier.size(width = 28.dp, height = 40.dp)) {
        val radius = (if (active) 2.1.dp else 1.8.dp).toPx()
        val gapX = 8.dp.toPx()
        val gapY = 7.dp.toPx()
        val startX = (size.width - gapX) / 2f
        val startY = (size.height - gapY * 2f) / 2f
        repeat(3) { row ->
            repeat(2) { col ->
                drawCircle(color, radius, Offset(startX + col * gapX, startY + row * gapY))
            }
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
            .popupScrim()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .popupCard(RoundedCornerShape(24.dp))
                .liquidGlass(RoundedCornerShape(24.dp), strong = true)
                .clickable(onClick = {})
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(stringResource(R.string.habit_new_group_title), LifePlusType.section)
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.ink.copy(alpha = 0.10f))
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
