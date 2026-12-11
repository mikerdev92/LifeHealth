package com.health.lifeplus.ui.dashboard

import com.health.lifeplus.ui.components.popupCard
import com.health.lifeplus.ui.components.popupScrim
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.health.lifeplus.data.text.AppText
import com.health.lifeplus.domain.formatLiveLine
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.health.lifeplus.R
import com.health.lifeplus.domain.PresentedItem
import com.health.lifeplus.domain.model.UndoKind
import com.health.lifeplus.ui.components.DashboardIconButton
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.itemColor

@Composable
fun DashboardOverlays(
    state: TodayUiState,
    onEvent: (TodayEvent) -> Unit,
) {
    val editor = state.editor
    var heldEditor by remember { mutableStateOf(editor) }
    if (editor != null) heldEditor = editor
    var heldUndo by remember { mutableStateOf(state.undoKind) }
    if (state.undoKind != null) heldUndo = state.undoKind
    val sheetOpen = editor != null || state.quickAddOpen
    BackHandler(enabled = sheetOpen) {
        if (editor != null) onEvent(TodayEvent.CloseEditor) else onEvent(TodayEvent.CloseQuickAdd)
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = sheetOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
        ) {
            Scrim {
                if (editor != null) onEvent(TodayEvent.CloseEditor) else onEvent(TodayEvent.CloseQuickAdd)
            }
        }
        AnimatedVisibility(
            visible = editor != null,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.86f, animationSpec = tween(280)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)),
        ) {
            heldEditor?.let { EditorDialog(it, onEvent) }
        }
        AnimatedVisibility(
            visible = state.quickAddOpen && editor == null,
            enter = slideInVertically(tween(340)) { it / 3 } + fadeIn(tween(220)) + scaleIn(initialScale = 0.94f),
            exit = slideOutVertically(tween(220)) { it / 3 } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            QuickAddSheet(state = state, onEvent = onEvent)
        }
        AnimatedVisibility(
            visible = state.undoKind != null && !sheetOpen,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = DashboardBarClearance),
        ) {
            heldUndo?.let { kind ->
                UndoBar(
                    kind = kind,
                    onUndo = { onEvent(TodayEvent.Undo) },
                    onDismiss = { onEvent(TodayEvent.DismissUndo) },
                )
            }
        }
    }
}

@Composable
private fun Scrim(onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.46f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    )
}

@Composable
private fun QuickAddSheet(
    state: TodayUiState,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifePlusColors.current
    val manualItems = remember(state.items) { state.items.filterNot { it.autoTracked } }
    val selected = manualItems.firstOrNull { it.id == state.quickAddItemId } ?: manualItems.firstOrNull()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .padding(horizontal = 12.dp)
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .glassSurface(24.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(vertical = 14.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            LifeText(stringResource(R.string.quick_add), LifePlusType.section, modifier = Modifier.weight(1f))
            DashboardIconButton(
                icon = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.close),
                onClick = { onEvent(TodayEvent.CloseQuickAdd) },
                container = colors.track,
                iconTint = Color.White,
                diameter = 32.dp,
            )
        }
        if (manualItems.isEmpty()) {
            LifeText(
                stringResource(R.string.quick_empty),
                LifePlusType.body,
                muted = true,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            return
        }
        HabitCarousel(
            items = manualItems,
            selectedId = selected?.id,
            onCentered = { id -> if (id != state.quickAddItemId) onEvent(TodayEvent.SelectQuickItem(id)) },
        )
        if (selected != null) {
            QuickAddBody(selected, onEvent)
        }
    }
}

private val OverColor = Color(0xFFE5484D)
private val CarouselSlot = 92.dp
private val CarouselOrb = 72.dp

/**
 * Habit icons in a snapping row. Whichever icon sits in the middle is the selected habit;
 * scroll or tap an icon to bring it to the middle.
 */
@Composable
private fun HabitCarousel(
    items: List<PresentedItem>,
    selectedId: Long?,
    onCentered: (Long) -> Unit,
) {
    val startIndex = remember { items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val centerIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: startIndex
        }
    }
    LaunchedEffect(items) {
        snapshotFlow { centerIndex }.distinctUntilChanged().collect { index ->
            items.getOrNull(index)?.let {
                if (it.id != selectedId) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCentered(it.id)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        val side = ((maxWidth - CarouselSlot) / 2).coerceAtLeast(0.dp)
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState),
            contentPadding = PaddingValues(horizontal = side),
            modifier = Modifier.fillMaxWidth().height(CarouselSlot + 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                Box(
                    Modifier
                        .width(CarouselSlot)
                        .graphicsLayer {
                            // Shrink and fade with distance from the middle.
                            val info = listState.layoutInfo
                            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                            val me = info.visibleItemsInfo.firstOrNull { it.index == index }
                            val distance = me?.let { abs(it.offset + it.size / 2f - center) / it.size } ?: 2f
                            val t = (1f - distance.coerceIn(0f, 1.6f) / 1.6f)
                            val scale = 0.62f + 0.38f * t
                            scaleX = scale
                            scaleY = scale
                            alpha = 0.45f + 0.55f * t
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { scope.launch { listState.animateScrollToItem(index) } }
                        .semantics { contentDescription = item.title },
                    contentAlignment = Alignment.Center,
                ) {
                    HabitOrb(
                        iconKey = item.iconKey,
                        tint = itemColor(item.colorKey),
                        diameter = CarouselOrb,
                        selected = index == centerIndex,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAddBody(item: PresentedItem, onEvent: (TodayEvent) -> Unit) {
    val colors = LocalLifePlusColors.current
    val locale = AppText.current.locale
    val tint = itemColor(item.colorKey)
    val line = remember(item, locale) {
        formatLiveLine(
            shown = item.total,
            goal = item.goalValue,
            hasGoal = item.hasGoal,
            duration = item.duration,
            grouped = item.grouped,
            decimals = item.decimals,
            unitLabel = item.unitLabel,
            locale = locale,
        )
    }
    val status = when {
        !item.hasGoal -> null
        item.aboveGoal -> stringResource(R.string.above_goal)
        item.met == true -> stringResource(R.string.total_goals_status_complete)
        else -> item.percent?.let { "${it.coerceAtMost(999)}%" } ?: stringResource(R.string.no_data)
    }
    val statusColor = when {
        item.aboveGoal -> OverColor
        item.met == true -> colors.positive
        else -> colors.muted
    }
    val fraction by animateFloatAsState(item.barFraction.coerceIn(0f, 1f), tween(420), label = "quickAddBar")
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = item.title,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "quickAddTitle",
        ) { title -> LifeText(title, LifePlusType.section, maxLines = 1) }
        Row(
            Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LifeText(line, LifePlusType.label, muted = !item.hasData)
            if (status != null) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    LifeText(status, LifePlusType.caption, color = statusColor, maxLines = 1)
                }
            }
        }
        if (item.hasGoal) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth(0.72f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.ink.copy(alpha = 0.08f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(if (item.aboveGoal) OverColor else tint),
                )
            }
        }
        Row(
            Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactChip(
                label = "− ${item.stepText}",
                filled = false,
                onClick = { if (item.canDecrease) onEvent(TodayEvent.Decrease(item.id)) },
                modifier = Modifier.weight(1f),
            )
            CompactChip(
                label = "+ ${item.stepText}",
                filled = true,
                onClick = { if (item.canIncrease) onEvent(TodayEvent.Increase(item.id)) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun EditorDialog(editor: EditorUi, onEvent: (TodayEvent) -> Unit) {
    val colors = LocalLifePlusColors.current
    var amount by remember(editor.recordId) { mutableStateOf(editor.initialValue) }
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .popupCard(RoundedCornerShape(22.dp))
                .glassSurface(22.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HabitOrb(editor.iconKey, itemColor(editor.colorKey), diameter = 32.dp)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    LifeText(stringResource(R.string.edit_entry), LifePlusType.section)
                    LifeText(editor.title, LifePlusType.caption, muted = true)
                }
            }
            BasicTextField(
                value = amount,
                onValueChange = { amount = sanitizeAmount(it, editor.decimals) },
                textStyle = LifePlusType.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.sun),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (editor.decimals == 0) KeyboardType.Number else KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.ink.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Row(
                Modifier.padding(top = 14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactChip(
                    label = stringResource(R.string.delete),
                    filled = false,
                    onClick = { onEvent(TodayEvent.DeleteRecord(editor.recordId)) },
                )
                CompactChip(
                    label = stringResource(R.string.cancel),
                    filled = false,
                    onClick = { onEvent(TodayEvent.CloseEditor) },
                    modifier = Modifier.weight(1f),
                )
                CompactChip(
                    label = stringResource(R.string.save),
                    filled = true,
                    onClick = {
                        val parsed = parseAmount(amount)
                        if (parsed != null) onEvent(TodayEvent.SaveEditor(parsed))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun UndoBar(
    kind: UndoKind,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val closeDescription = stringResource(R.string.close)
    val message = when (kind) {
        UndoKind.ENTRY -> stringResource(R.string.undo_entry)
        UndoKind.EDIT -> stringResource(R.string.undo_edit)
        UndoKind.DELETE -> stringResource(R.string.undo_delete)
        UndoKind.NOTE -> stringResource(R.string.undo_note)
    }
    val colors = LocalLifePlusColors.current
    Row(
        modifier = modifier
            .glassSurface(16.dp)
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LifeText(message, LifePlusType.label, modifier = Modifier.weight(1f))
        DashboardIconButton(
            icon = painterResource(R.drawable.ic_undo),
            contentDescription = stringResource(R.string.undo),
            onClick = onUndo,
            container = colors.sun,
            iconTint = colors.onSun,
            emphasis = true,
            diameter = 32.dp,
        )
        DashboardIconButton(
            icon = painterResource(R.drawable.ic_close),
            contentDescription = closeDescription,
            onClick = onDismiss,
            container = colors.track,
            iconTint = Color.White,
            diameter = 32.dp,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

private fun sanitizeAmount(raw: String, decimals: Int): String {
    return buildString {
        var dot = false
        raw.replace(',', '.').forEach { char ->
            if (length >= 8) return@forEach
            when {
                char.isDigit() -> append(char)
                char == '.' && decimals > 0 && !dot -> {
                    dot = true
                    append(char)
                }
            }
        }
    }
}

private fun parseAmount(raw: String): Double? {
    val text = raw.trim().replace(',', '.')
    if (text.isEmpty() || text == ".") return null
    return text.toDoubleOrNull()
}
