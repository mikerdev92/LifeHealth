package com.health.lifeplus.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AppEnvironment
import com.health.lifeplus.domain.formatMinutes
import com.health.lifeplus.domain.formatPlain
import com.health.lifeplus.ui.components.GlossyButtonSurface
import com.health.lifeplus.ui.components.HabitOrb
import com.health.lifeplus.ui.components.glossyButtonInk
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.dashboard.CompactChip
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.SettingsPageHeader
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.environmentBackgroundRes
import com.health.lifeplus.ui.theme.environmentLabel
import com.health.lifeplus.ui.theme.isDarkUi
import com.health.lifeplus.ui.theme.itemColor
import com.health.lifeplus.widget.LifePlusWidgetReceiver
import com.health.lifeplus.widget.WidgetLayoutSize
import com.health.lifeplus.widget.WidgetSurfaceStyle

@Composable
fun WidgetDesignerScreen(
    onBack: () -> Unit,
    viewModel: WidgetDesignerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    val context = LocalContext.current
    val canPin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
    val scroll = rememberScrollState()

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = DashboardBarClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsPageHeader(
                title = stringResource(R.string.widget_designer_title),
                subtitle = stringResource(R.string.me_widgets_body),
                onBack = onBack,
            )

            Column(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(22.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            LifeText(stringResource(R.string.widget_preview), LifePlusType.section)
            WidgetPreviewCard(state)

            LifeText(stringResource(R.string.widget_layout), LifePlusType.section)
                SizeChoiceRow(selected = state.layoutSize, onSelect = viewModel::setLayout)

                LifeText(stringResource(R.string.widget_style), LifePlusType.section)
                FullWidthChoices(
                    WidgetSurfaceStyle.entries.map { style ->
                        WidthChoice(styleLabel(style), state.style == style) { viewModel.setStyle(style) }
                    },
                )

                LifeText(stringResource(R.string.widget_theme), LifePlusType.section)
                WidgetThemeRow(
                    selected = state.environment,
                    onSelect = viewModel::setEnvironment,
                )

                LifeText(stringResource(R.string.widget_opacity), LifePlusType.section)
                FullWidthChoices(
                    listOf(60, 75, 88, 100).map { value ->
                        WidthChoice("$value%", state.opacityPercent == value) { viewModel.setOpacity(value) }
                    },
                )

                LifeText(stringResource(R.string.widget_display), LifePlusType.section)
                MultiCheckGroup(
                    options = listOf(
                        CheckOption(stringResource(R.string.widget_toggle_progress), state.showProgress) {
                            viewModel.setShowProgress(!state.showProgress)
                        },
                        CheckOption(stringResource(R.string.widget_toggle_date), state.showDate) {
                            viewModel.setShowDate(!state.showDate)
                        },
                        CheckOption(stringResource(R.string.widget_toggle_actions), state.showActions) {
                            viewModel.setShowActions(!state.showActions)
                        },
                    ),
                )

                LifeText(stringResource(R.string.widget_profile), LifePlusType.section)
                RadioCheckGroup(
                    options = listOf(
                        CheckOption(stringResource(R.string.widget_profile_active), state.followActiveProfile) {
                            viewModel.setFollowActiveProfile(true)
                        },
                        CheckOption(stringResource(R.string.widget_profile_fixed), !state.followActiveProfile) {
                            viewModel.setFollowActiveProfile(false)
                        },
                    ),
                )

                LifeText(stringResource(R.string.widget_items), LifePlusType.section)
                LifeText(
                    stringResource(R.string.widget_items_hint),
                    LifePlusType.caption,
                    muted = true,
                )
                if (state.items.isEmpty()) {
                    LifeText(
                        stringResource(R.string.widget_items_empty),
                        LifePlusType.caption,
                        muted = true,
                    )
                } else {
                    WidgetItemList(
                        items = state.items,
                        onToggle = viewModel::toggleItem,
                        onMoveUp = viewModel::moveItemUp,
                        onMoveDown = viewModel::moveItemDown,
                    )
                }

                    CompactChip(
                    label = if (state.saving) {
                        stringResource(R.string.widget_saving)
                    } else {
                        stringResource(R.string.widget_save)
                    },
                    filled = true,
                    onClick = { if (!state.saving) viewModel.save() },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.savedMessage != null) {
                    LifeText(
                        stringResource(R.string.widget_saved),
                        LifePlusType.caption,
                        color = colors.positive,
                    )
                }

                LifeText(stringResource(R.string.widget_how_title), LifePlusType.section)
                LifeText(
                    stringResource(R.string.widget_how_body),
                    LifePlusType.caption,
                    muted = true,
                )
                if (canPin) {
                    CompactChip(
                        label = stringResource(R.string.widget_add_home),
                        filled = false,
                        onClick = { requestPinWidget(context) },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetItemList(
    items: List<DesignerItem>,
    onToggle: (Long) -> Unit,
    onMoveUp: (Long) -> Unit,
    onMoveDown: (Long) -> Unit,
) {
    val latest by rememberUpdatedState(items)
    val moveUp by rememberUpdatedState(onMoveUp)
    val moveDown by rememberUpdatedState(onMoveDown)
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    items.forEach { item ->
        key(item.id) {
            WidgetItemRow(
                item = item,
                dragging = draggingId == item.id,
                dragOffset = if (draggingId == item.id) dragOffset else 0f,
                onToggle = { onToggle(item.id) },
                onDragStart = {
                    draggingId = item.id
                    dragOffset = 0f
                },
                onDrag = { delta, rowPx ->
                    dragOffset += delta
                    val current = latest.indexOfFirst { it.id == item.id }
                    if (current < 0) return@WidgetItemRow
                    val next = latest.getOrNull(current + 1)
                    val previous = latest.getOrNull(current - 1)
                    if (dragOffset > rowPx && next?.selected == true) {
                        moveDown(item.id)
                        dragOffset -= rowPx
                    } else if (dragOffset < -rowPx && previous?.selected == true) {
                        moveUp(item.id)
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
private fun WidgetItemRow(
    item: DesignerItem,
    dragging: Boolean,
    dragOffset: Float,
    onToggle: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    val startDrag by rememberUpdatedState(onDragStart)
    val dragBy by rememberUpdatedState(onDrag)
    val endDrag by rememberUpdatedState(onDragEnd)
                Row(
                    Modifier
                        .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffset
                scaleX = if (dragging) 1.03f else 1f
                scaleY = if (dragging) 1.03f else 1f
            }
            .shadow(if (dragging) 10.dp else 0.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color(0xFF2A2440) else Color.White.copy(alpha = 0.72f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (item.selected) {
            DragHandle(
                Modifier.pointerInput(item.id) {
                    val rowPx = 72.dp.toPx()
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startDrag() },
                        onDragEnd = { endDrag() },
                        onDragCancel = { endDrag() },
                        onDrag = { change, amount ->
                            change.consume()
                            dragBy(amount.y, rowPx)
                        },
                    )
                },
            )
        }
        HabitOrb(
            iconKey = item.iconKey,
            tint = itemColor(item.colorKey),
            diameter = 42.dp,
            selected = item.selected,
        )
        Column(Modifier.weight(1f)) {
            LifeText(item.title, LifePlusType.label, maxLines = 1)
            LifeText(
                item.unitLabel.ifBlank {
                    if (item.selected) stringResource(R.string.widget_item_on) else stringResource(R.string.widget_item_off)
                },
                LifePlusType.caption,
                muted = true,
                maxLines = 1,
            )
        }
        ItemToggleButton(selected = item.selected, onClick = onToggle)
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
private fun SizeChoiceRow(
    selected: WidgetLayoutSize,
    onSelect: (WidgetLayoutSize) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetLayoutSize.entries.forEach { size ->
            val on = size == selected
            GlossyButtonSurface(
                onClick = { onSelect(size) },
                modifier = Modifier.weight(1f),
                filled = on,
                minHeight = 78.dp,
                contentPadding = PaddingValues(vertical = 8.dp),
                contentDescription = sizeLabel(size),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SizeGlyph(size = size, selected = on)
                    LifeText(
                        sizeLabel(size),
                        LifePlusType.caption,
                        color = glossyButtonInk(on),
                        maxLines = 1,
                    )
                    LifeText(
                        when (size) {
                            WidgetLayoutSize.SMALL -> "2×2"
                            WidgetLayoutSize.MEDIUM -> "2×4"
                            WidgetLayoutSize.LARGE -> "4×4"
                        },
                        LifePlusType.caption,
                        color = if (on) glossyButtonInk(true) else colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SizeGlyph(size: WidgetLayoutSize, selected: Boolean) {
    val colors = LocalLifePlusColors.current
    val tint = if (selected) colors.onSun else colors.sun
    val columns = if (size == WidgetLayoutSize.SMALL) 2 else 2
    val rows = when (size) {
        WidgetLayoutSize.SMALL -> 2
        WidgetLayoutSize.MEDIUM -> 3
        WidgetLayoutSize.LARGE -> 4
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(columns) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(tint.copy(alpha = 0.85f)),
                    )
                }
            }
        }
    }
}

private data class WidthChoice(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

private data class CheckOption(
    val label: String,
    val checked: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun MultiCheckGroup(options: List<CheckOption>) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(18.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            CheckRow(
                label = option.label,
                checked = option.checked,
                radio = false,
                onClick = option.onClick,
            )
        }
    }
}

@Composable
private fun RadioCheckGroup(options: List<CheckOption>) {
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(18.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            CheckRow(
                label = option.label,
                checked = option.checked,
                radio = true,
                onClick = option.onClick,
            )
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    radio: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (radio) {
            RadioMark(checked = checked)
        } else {
            CheckMark(checked = checked)
        }
        LifeText(
            label,
            LifePlusType.label,
            color = if (checked) colors.ink else colors.muted,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CheckMark(checked: Boolean) {
    val colors = LocalLifePlusColors.current
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(24.dp)
            .clip(shape)
            .background(
                if (checked) {
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.92f), colors.sun.copy(alpha = 0.88f)))
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (colors.isDarkUi()) 0.12f else 0.55f),
                            Color.White.copy(alpha = if (colors.isDarkUi()) 0.06f else 0.28f),
                        ),
                    )
                },
            )
            .border(
                width = 1.5.dp,
                color = if (checked) colors.sun else colors.sun.copy(alpha = 0.55f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            LifeText("✓", LifePlusType.caption, color = colors.onSun)
        }
    }
}

@Composable
private fun RadioMark(checked: Boolean) {
    val colors = LocalLifePlusColors.current
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(
                if (checked) {
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), colors.sun.copy(alpha = 0.85f)))
                } else {
                    Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = if (colors.isDarkUi()) 0.14f else 0.55f),
                            Color.White.copy(alpha = if (colors.isDarkUi()) 0.06f else 0.28f),
                        ),
                    )
                },
            )
            .border(
                width = 1.5.dp,
                color = if (checked) colors.sun else colors.sun.copy(alpha = 0.55f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.onSun),
            )
        }
    }
}

@Composable
private fun ItemToggleButton(selected: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (selected) R.string.widget_remove else R.string.widget_add)
    GlossyButtonSurface(
        onClick = onClick,
        modifier = Modifier.size(42.dp),
        filled = selected,
        compact = true,
        shape = CircleShape,
        minHeight = 42.dp,
        contentPadding = PaddingValues(0.dp),
        contentDescription = label,
    ) {
        Image(
            painter = painterResource(if (selected) R.drawable.ic_remove else R.drawable.ic_add),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(glossyButtonInk(selected)),
        )
    }
}

@Composable
private fun FullWidthChoices(options: List<WidthChoice>, stacked: Boolean = false) {
    if (stacked) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                CompactChip(
                    label = option.label,
                    filled = option.selected,
                    onClick = option.onClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                CompactChip(
                    label = option.label,
                    filled = option.selected,
                    onClick = option.onClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WidgetThemeRow(
    selected: AppEnvironment,
    onSelect: (AppEnvironment) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppEnvironment.entries.forEach { environment ->
            val isSelected = environment == selected
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .width(92.dp)
                    .clip(shape)
                    .background(colors.glass.copy(alpha = 0.72f))
                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.sun else colors.glassBorder, shape)
                    .clickable { onSelect(environment) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    Image(
                        painter = painterResource(environmentBackgroundRes(environment)),
                        contentDescription = themeLabel(environment),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isSelected) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(colors.sun),
                            contentAlignment = Alignment.Center,
                        ) {
                            LifeText("✓", LifePlusType.caption, color = colors.onSun)
                        }
                    }
                }
                LifeText(themeLabel(environment), LifePlusType.caption, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PreviewStepButton(label: String, ink: Color) {
    Box(
        Modifier
            .size(34.dp)
            .shadow(3.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.82f))
            .border(1.5.dp, ink.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        LifeText(label, LifePlusType.section, color = ink)
    }
}

@Composable
private fun ShimmerProgress(
    ratio: Float,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = ratio.coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "widgetProgress",
    )
    val sheen by rememberInfiniteTransition(label = "widgetSheen").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "widgetSheenShift",
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.horizontalGradient(
                        0f to accent.copy(alpha = 0.8f),
                        (sheen - 0.18f).coerceIn(0f, 1f) to accent,
                        sheen.coerceIn(0f, 1f) to Color.White.copy(alpha = 0.95f),
                        (sheen + 0.16f).coerceIn(0f, 1f) to accent,
                        1f to accent,
                    ),
                ),
        )
    }
}

@Composable
private fun WidgetPreviewCard(state: WidgetDesignerState) {
    val colors = LocalLifePlusColors.current
    val height = when (state.layoutSize) {
        WidgetLayoutSize.SMALL -> 210.dp
        WidgetLayoutSize.MEDIUM -> 340.dp
        WidgetLayoutSize.LARGE -> 470.dp
    }
    val dark = state.environment.usesDarkTheme
    val ink = if (dark) Color(0xFFF7F4FF) else Color(0xFF241A14)
    val muted = ink.copy(alpha = 0.72f)
    val accent = previewAccent(state.environment.palette)
    val dateLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    val timeLabel = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    val veil = if (dark) Color.Black else Color.White
    val veilAlpha = when (state.style) {
        WidgetSurfaceStyle.GLASS -> 0.22f
        WidgetSurfaceStyle.SOFT -> 0.4f
        WidgetSurfaceStyle.SOLID -> 0.72f
    } * (state.opacityPercent / 100f)
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .border(1.dp, colors.glassBorder, shape),
    ) {
        Image(
            painter = painterResource(environmentBackgroundRes(state.environment)),
            contentDescription = themeLabel(state.environment),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(veil.copy(alpha = veilAlpha)))
        Column(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
        ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                LifeText(stringResource(R.string.app_name), LifePlusType.section, color = ink)
                if (state.showDate) {
                    LifeText(dateLabel, LifePlusType.caption, color = muted)
                }
            }
            if (state.showDate) {
                LifeText(timeLabel, LifePlusType.label, color = ink)
            }
        }
        val previewItems = state.items.filter { it.selected }.take(
            when (state.layoutSize) {
                WidgetLayoutSize.SMALL -> 2
                WidgetLayoutSize.MEDIUM -> 4
                WidgetLayoutSize.LARGE -> 6
            },
        )
        if (previewItems.isEmpty()) {
            LifeText(
                stringResource(R.string.quick_empty),
                LifePlusType.caption,
                color = muted,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            previewItems.forEachIndexed { index, item ->
                Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    val ratio = listOf(0.5f, 0.5f, 0.6f, 0.48f, 0.92f, 0.83f)[index % 6]
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HabitOrb(
                            iconKey = item.iconKey,
                            tint = itemColor(item.colorKey),
                            diameter = 46.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            LifeText(item.title, LifePlusType.label, color = ink, maxLines = 1)
                            LifeText(previewDetail(item, ratio), LifePlusType.caption, color = muted, maxLines = 1)
                            if (state.showProgress && item.goal != null && item.goal > 0.0) {
                                ShimmerProgress(
                                    ratio = ratio,
                                    accent = accent,
                                    track = muted.copy(alpha = 0.22f),
                                    modifier = Modifier.padding(top = 5.dp),
                                )
                            }
                        }
                        if (state.showActions) {
                            PreviewStepButton("−", ink)
                            PreviewStepButton("+", ink)
                        }
                    }
                }
            }
        }
        LifeText(
            stringResource(
                R.string.widget_preview_size,
                sizeLabel(state.layoutSize),
                styleLabel(state.style),
            ) + " · ${state.opacityPercent}%",
            LifePlusType.caption,
            color = muted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
}

private fun previewDetail(item: DesignerItem, ratio: Float): String {
    val goal = item.goal ?: return item.unitLabel.ifBlank { "—" }
    if (goal <= 0.0) return item.unitLabel.ifBlank { "—" }
    val minutes = item.unitLabel.equals("min", ignoreCase = true)
    val current = goal * ratio
    val currentText = if (minutes) formatMinutes(current) else formatPlain(current, 0, Locale.getDefault())
    val goalText = if (minutes) formatMinutes(goal) else formatPlain(goal, 0, Locale.getDefault())
    return if (minutes) "$currentText / $goalText" else "$currentText / $goalText ${item.unitLabel}".trim()
}

private fun previewAccent(palette: com.health.lifeplus.data.preferences.LifePalette): Color = when (palette) {
    com.health.lifeplus.data.preferences.LifePalette.SUNSET -> Color(0xFFE8A87C)
    com.health.lifeplus.data.preferences.LifePalette.TWILIGHT -> Color(0xFF9B8CDB)
    com.health.lifeplus.data.preferences.LifePalette.FOREST -> Color(0xFF6FAF8A)
    com.health.lifeplus.data.preferences.LifePalette.OCEAN -> Color(0xFF6BA3C9)
    com.health.lifeplus.data.preferences.LifePalette.AURORA -> Color(0xFF88C0D0)
}

private fun themeLabel(environment: AppEnvironment): String = when (environment) {
    AppEnvironment.BOY -> "Guy"
    else -> environmentLabel(environment)
}

@Composable
private fun sizeLabel(size: WidgetLayoutSize): String = when (size) {
    WidgetLayoutSize.SMALL -> stringResource(R.string.widget_size_small)
    WidgetLayoutSize.MEDIUM -> stringResource(R.string.widget_size_medium)
    WidgetLayoutSize.LARGE -> stringResource(R.string.widget_size_large)
}

@Composable
private fun styleLabel(style: WidgetSurfaceStyle): String = when (style) {
    WidgetSurfaceStyle.GLASS -> stringResource(R.string.widget_style_glass)
    WidgetSurfaceStyle.SOFT -> stringResource(R.string.widget_style_soft)
    WidgetSurfaceStyle.SOLID -> stringResource(R.string.widget_style_solid)
}

private fun requestPinWidget(context: android.content.Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, LifePlusWidgetReceiver::class.java)
    val success = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, LifePlusWidgetReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    manager.requestPinAppWidget(provider, null, success)
}
