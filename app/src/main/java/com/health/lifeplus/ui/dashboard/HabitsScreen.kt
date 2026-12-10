package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.popupCard
import com.health.lifeplus.ui.components.popupScrim
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
                DraggableCategoryList(
                    categories = categories,
                    habitsByCategory = habitsByCategory,
                    canDeleteGroup = { viewModel.canDeleteGroup(it, state) },
                    onAddHabit = onAddHabit,
                    onEdit = onEditItem,
                    onDeleteGroup = { confirmDeleteGroup = it },
                    onDeleteHabit = { confirmDeleteHabit = it },
                    onMoveGroupUp = viewModel::moveGroupUp,
                    onMoveGroupDown = viewModel::moveGroupDown,
                    onMoveHabitUp = viewModel::moveHabitUp,
                    onMoveHabitDown = viewModel::moveHabitDown,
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
private fun DraggableCategoryList(
    categories: List<String>,
    habitsByCategory: Map<String, List<CatalogHabit>>,
    canDeleteGroup: (String) -> Boolean,
    onAddHabit: (String) -> Unit,
    onEdit: (Long) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
    onMoveGroupUp: (String) -> Unit,
    onMoveGroupDown: (String) -> Unit,
    onMoveHabitUp: (Long) -> Unit,
    onMoveHabitDown: (Long) -> Unit,
) {
    val latest by rememberUpdatedState(categories)
    val moveUp by rememberUpdatedState(onMoveGroupUp)
    val moveDown by rememberUpdatedState(onMoveGroupDown)
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }

    categories.forEach { category ->
        key(category) {
            val dragging = draggingKey == category
            HabitCategoryCard(
                category = category,
                habits = habitsByCategory[category].orEmpty(),
                canDeleteGroup = canDeleteGroup(category),
                dragging = dragging,
                dragOffset = if (dragging) dragOffset else 0f,
                onAddHabit = { onAddHabit(category) },
                onEdit = onEdit,
                onDeleteGroup = { onDeleteGroup(category) },
                onDeleteHabit = onDeleteHabit,
                onMoveHabitUp = onMoveHabitUp,
                onMoveHabitDown = onMoveHabitDown,
                onHeightChanged = { height ->
                    if (height > 0f) rowHeightPx = height
                },
                onDragStart = {
                    draggingKey = category
                    dragOffset = 0f
                },
                onDrag = { delta ->
                    dragOffset += delta
                    val threshold = rowHeightPx.takeIf { it > 0f } ?: return@HabitCategoryCard
                    val current = latest.indexOf(category)
                    if (current < 0) return@HabitCategoryCard
                    if (dragOffset > threshold && current < latest.lastIndex) {
                        moveDown(category)
                        dragOffset -= threshold
                    } else if (dragOffset < -threshold && current > 0) {
                        moveUp(category)
                        dragOffset += threshold
                    }
                },
                onDragEnd = {
                    draggingKey = null
                    dragOffset = 0f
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
    dragging: Boolean,
    dragOffset: Float,
    onAddHabit: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleteGroup: () -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
    onMoveHabitUp: (Long) -> Unit,
    onMoveHabitDown: (Long) -> Unit,
    onHeightChanged: (Float) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val startDrag by rememberUpdatedState(onDragStart)
    val dragBy by rememberUpdatedState(onDrag)
    val endDrag by rememberUpdatedState(onDragEnd)
    Column(
        Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .onSizeChanged { onHeightChanged(it.height.toFloat()) }
            .graphicsLayer {
                translationY = dragOffset
                scaleX = if (dragging) 1.02f else 1f
                scaleY = if (dragging) 1.02f else 1f
            }
            .shadow(if (dragging) 10.dp else 0.dp, RoundedCornerShape(22.dp))
            .glassSurface(22.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DragHandle(
                Modifier.pointerInput(category) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startDrag() },
                        onDragEnd = { endDrag() },
                        onDragCancel = { endDrag() },
                        onDrag = { change, amount ->
                            change.consume()
                            dragBy(amount.y)
                        },
                    )
                },
            )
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
                onEdit = onEdit,
                onDeleteHabit = onDeleteHabit,
                onMoveUp = onMoveHabitUp,
                onMoveDown = onMoveHabitDown,
            )
        }
    }
}

@Composable
private fun DraggableHabitList(
    habits: List<CatalogHabit>,
    onEdit: (Long) -> Unit,
    onDeleteHabit: (CatalogHabit) -> Unit,
    onMoveUp: (Long) -> Unit,
    onMoveDown: (Long) -> Unit,
) {
    val latest by rememberUpdatedState(habits)
    val moveUp by rememberUpdatedState(onMoveUp)
    val moveDown by rememberUpdatedState(onMoveDown)
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { 56.dp.toPx() }

    habits.forEach { habit ->
        key(habit.id) {
            HabitEditRow(
                habit = habit,
                dragging = draggingId == habit.id,
                dragOffset = if (draggingId == habit.id) dragOffset else 0f,
                onEdit = onEdit,
                onDelete = if (habit.builtInKey == null) {
                    { onDeleteHabit(habit) }
                } else {
                    null
                },
                onDragStart = {
                    draggingId = habit.id
                    dragOffset = 0f
                },
                onDrag = { delta ->
                    dragOffset += delta
                    val current = latest.indexOfFirst { it.id == habit.id }
                    if (current < 0) return@HabitEditRow
                    if (dragOffset > rowPx && current < latest.lastIndex) {
                        moveDown(habit.id)
                        dragOffset -= rowPx
                    } else if (dragOffset < -rowPx && current > 0) {
                        moveUp(habit.id)
                        dragOffset += rowPx
                    }
                },
                onDragEnd = {
                    draggingId = null
                    dragOffset = 0f
                },
            )
        }
    }
}

@Composable
private fun HabitEditRow(
    habit: CatalogHabit,
    dragging: Boolean,
    dragOffset: Float,
    onEdit: (Long) -> Unit,
    onDelete: (() -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val tint = itemColor(habit.colorKey)
    val startDrag by rememberUpdatedState(onDragStart)
    val dragBy by rememberUpdatedState(onDrag)
    val endDrag by rememberUpdatedState(onDragEnd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffset
                scaleX = if (dragging) 1.03f else 1f
                scaleY = if (dragging) 1.03f else 1f
            }
            .shadow(if (dragging) 8.dp else 0.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (dragging) LocalLifePlusColors.current.glass.copy(alpha = 0.95f)
                else Color.Transparent,
            )
            .clickable { onEdit(habit.id) }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DragHandle(
            Modifier.pointerInput(habit.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startDrag() },
                    onDragEnd = { endDrag() },
                    onDragCancel = { endDrag() },
                    onDrag = { change, amount ->
                        change.consume()
                        dragBy(amount.y)
                    },
                )
            },
        )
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
private fun DragHandle(modifier: Modifier = Modifier) {
    val color = LocalLifePlusColors.current.muted
    Canvas(modifier.size(width = 22.dp, height = 32.dp)) {
        val radius = 1.7.dp.toPx()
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
