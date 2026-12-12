package com.health.lifeplus.ui.widget

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.draw.alpha
import com.health.lifeplus.ui.components.loopFloat
import com.health.lifeplus.ui.components.OnScreen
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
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
import com.health.lifeplus.ui.components.ReorderViewport
import com.health.lifeplus.ui.components.rememberReorderState
import com.health.lifeplus.ui.components.rememberReorderViewport
import com.health.lifeplus.ui.components.reorderHandle
import com.health.lifeplus.ui.components.reorderItem
import com.health.lifeplus.ui.components.reorderViewport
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
import com.health.lifeplus.widget.normalizeEmergencyNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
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
    val viewport = rememberReorderViewport(scroll)

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .reorderViewport(viewport, bottomInset = DashboardBarClearance),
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
            OnScreen(eager = true) { WidgetPreviewCard(state) }

                LifeText(stringResource(R.string.widget_layout), LifePlusType.section)
                FullWidthChoices(
                    listOf(
                        WidgetLayoutSize.LARGE to "4×4",
                        WidgetLayoutSize.MEDIUM to "4×2",
                        WidgetLayoutSize.SMALL to "2×2",
                    ).map { (size, label) ->
                        WidthChoice(label, state.layoutSize == size) { viewModel.setLayout(size) }
                    },
                )

                LifeText(stringResource(R.string.widget_style), LifePlusType.section)
                // Low effects have no glass: the widget is always Solid, so the choice is locked.
                val effectsLevel = com.health.lifeplus.ui.theme.LocalEffectsLevel.current
                val styleAvailable = effectsLevel != com.health.lifeplus.domain.EffectsLevel.LOW
                val shownStyle = com.health.lifeplus.widget.effectiveWidgetStyle(state.style, effectsLevel)
                FullWidthChoices(
                    WidgetSurfaceStyle.entries.map { style ->
                        WidthChoice(styleLabel(style), shownStyle == style) { viewModel.setStyle(style) }
                    },
                    enabled = styleAvailable,
                )
                if (!styleAvailable) {
                    LifeText(stringResource(R.string.widget_style_needs_glass), LifePlusType.caption, muted = true)
                }

                LifeText(stringResource(R.string.widget_theme), LifePlusType.section)
                OnScreen(placeholderHeight = 110.dp) { WidgetThemeRow(
                    selected = state.environment,
                    onSelect = viewModel::setEnvironment,
                ) }

                LifeText(stringResource(R.string.widget_opacity), LifePlusType.section)
                FullWidthChoices(
                    listOf(60, 75, 88, 100).map { value ->
                        WidthChoice("$value%", state.opacityPercent == value) { viewModel.setOpacity(value) }
                    },
                )

                LifeText(stringResource(R.string.widget_display), LifePlusType.section)
                OnScreen(placeholderHeight = 150.dp) { MultiCheckGroup(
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
                ) }

                LifeText(stringResource(R.string.widget_emergency), LifePlusType.section)
                OnScreen(placeholderHeight = 140.dp) { EmergencyCallEditor(
                    enabled = state.emergencyEnabled,
                    numbers = state.emergencyNumbers,
                    onToggle = { viewModel.setEmergencyEnabled(!state.emergencyEnabled) },
                    onAdd = viewModel::addEmergencyNumber,
                    onRemove = viewModel::removeEmergencyNumber,
                ) }

                LifeText(stringResource(R.string.widget_profile), LifePlusType.section)
                OnScreen(placeholderHeight = 100.dp) { RadioCheckGroup(
                    options = listOf(
                        CheckOption(stringResource(R.string.widget_profile_active), state.followActiveProfile) {
                            viewModel.setFollowActiveProfile(true)
                        },
                        CheckOption(stringResource(R.string.widget_profile_fixed), !state.followActiveProfile) {
                            viewModel.setFollowActiveProfile(false)
                        },
                    ),
                ) }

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
                        viewport = viewport,
                        onReorder = viewModel::reorderItems,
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
    viewport: ReorderViewport,
    onReorder: (List<Long>) -> Unit,
) {
    // Items on the widget come first, in widget order; only those can be dragged.
    val selected = remember(items) { items.filter { it.selected } }
    val selectedIds = remember(selected) { selected.map { it.id } }
    val byId = remember(items) { items.associateBy { it.id } }
    val highlight = LocalLifePlusColors.current.sun
    val state = rememberReorderState(
        source = selectedIds,
        spacing = 12.dp,
        viewport = viewport,
        onCommit = onReorder,
    )
    state.displayed(selectedIds).forEach { id ->
        val item = byId[id] ?: return@forEach
        key(id) {
            WidgetItemRow(
                item = item,
                dragging = state.draggingKey == id,
                itemModifier = Modifier.reorderItem(state, id, corner = 16.dp, highlight = highlight),
                handleModifier = Modifier.reorderHandle(state, id),
                onToggle = { onToggle(id) },
            )
        }
    }
    items.filter { !it.selected }.forEach { item ->
        key(item.id) {
            WidgetItemRow(
                item = item,
                dragging = false,
                itemModifier = Modifier,
                handleModifier = Modifier,
                onToggle = { onToggle(item.id) },
            )
        }
    }
}

@Composable
private fun WidgetItemRow(
    item: DesignerItem,
    dragging: Boolean,
    itemModifier: Modifier,
    handleModifier: Modifier,
    onToggle: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    Row(
        Modifier
            .fillMaxWidth()
            .then(itemModifier)
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color(0xFF2A2440) else Color.White.copy(alpha = 0.72f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (item.selected) {
            DragHandle(handleModifier, active = dragging)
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
                com.health.lifeplus.domain.Labels.unit(item.unitLabel, 2.0).ifBlank {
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
private fun FullWidthChoices(options: List<WidthChoice>, stacked: Boolean = false, enabled: Boolean = true) {
    if (!enabled) {
        // Locked: dimmed, and taps do nothing.
        Row(
            Modifier
                .fillMaxWidth()
                .alpha(0.4f)
                .semantics { disabled() },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                CompactChip(label = option.label, filled = option.selected, onClick = {}, modifier = Modifier.weight(1f))
            }
        }
        return
    }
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
    val sheen by rememberInfiniteTransition(label = "widgetSheen").loopFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "widgetSheenShift",
        enabled = com.health.lifeplus.ui.components.rememberMotionEnabled(),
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
    val shape = RoundedCornerShape(22.dp)
    val ambientChoice = com.health.lifeplus.ui.theme.LocalAmbientChoice.current
    val effectsLevel = com.health.lifeplus.ui.theme.LocalEffectsLevel.current
    // Built once per setting/data change; the preview animates without rebuilding it.
    val renderState = remember(state, ambientChoice, effectsLevel) {
        com.health.lifeplus.widget.WidgetRenderState(
            locked = false,
            lines = state.lines,
            layoutSize = state.layoutSize,
            style = state.style,
            opacityPercent = state.opacityPercent,
            environment = state.environment,
            // Same rules as the home widget: living background on High only.
            ambientEffect = if (effectsLevel == com.health.lifeplus.domain.EffectsLevel.HIGH) ambientChoice.resolve(state.environment)
            else com.health.lifeplus.data.preferences.AmbientEffect.OFF,
            effects = effectsLevel,
            showProgress = state.showProgress,
            showDate = state.showDate,
            showActions = state.showActions,
            emergencyEnabled = state.emergencyEnabled,
            emergencyNumbers = state.emergencyNumbers,
            dateLabel = "",
            timeLabel = "",
        )
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Preview the chosen home size; on the Home screen the layout follows the real widget size.
        val (w, h) = com.health.lifeplus.widget.WidgetGeometry.previewSize(state.layoutSize, maxWidth.value)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            WidgetLivePreview(renderState, widthDp = w, heightDp = h)
        }
    }
}

@Composable
private fun EmergencyCallEditor(
    enabled: Boolean,
    numbers: List<String>,
    onToggle: () -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val colors = LocalLifePlusColors.current
    var draft by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(18.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CheckRow(
            label = stringResource(R.string.widget_emergency_toggle),
            checked = enabled,
            radio = false,
            onClick = onToggle,
        )
        if (enabled) {
            LifeText(
                stringResource(R.string.widget_emergency_hint),
                LifePlusType.caption,
                muted = true,
            )
            numbers.forEach { number ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LifeText(number, LifePlusType.body, modifier = Modifier.weight(1f))
                    LifeText(
                        stringResource(R.string.widget_remove),
                        LifePlusType.caption,
                        color = Color(0xFFD23B3B),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onRemove(number) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' } },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.ink, fontSize = LifePlusType.body.fontSize),
                    cursorBrush = SolidColor(colors.ink),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.glass)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    decorationBox = { inner ->
                        Box {
                            if (draft.isEmpty()) {
                                LifeText(
                                    stringResource(R.string.widget_emergency_number),
                                    LifePlusType.caption,
                                    muted = true,
                                )
                            }
                            inner()
                        }
                    },
                )
                GlossyButtonSurface(
                    onClick = {
                        if (normalizeEmergencyNumber(draft).count(Char::isDigit) >= 3) {
                            onAdd(draft)
                            draft = ""
                        }
                    },
                    filled = true,
                    minHeight = 40.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    contentDescription = stringResource(R.string.widget_emergency_add),
                ) {
                    LifeText(
                        stringResource(R.string.widget_emergency_add),
                        LifePlusType.caption,
                        color = glossyButtonInk(true),
                        maxLines = 1,
                    )
                }
            }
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
    return if (minutes) "$currentText / $goalText" else "$currentText / $goalText ${com.health.lifeplus.domain.Labels.unit(item.unitLabel, goal)}".trim()
}

private fun previewAccent(palette: com.health.lifeplus.data.preferences.LifePalette): Color = when (palette) {
    com.health.lifeplus.data.preferences.LifePalette.SUNSET -> Color(0xFFE8A87C)
    com.health.lifeplus.data.preferences.LifePalette.TWILIGHT -> Color(0xFF9B8CDB)
    com.health.lifeplus.data.preferences.LifePalette.FOREST -> Color(0xFF6FAF8A)
    com.health.lifeplus.data.preferences.LifePalette.OCEAN -> Color(0xFF6BA3C9)
    com.health.lifeplus.data.preferences.LifePalette.AURORA -> Color(0xFF88C0D0)
}

private fun themeLabel(environment: AppEnvironment): String = when (environment) {
    AppEnvironment.BOY -> com.health.lifeplus.domain.Labels.text("widgetTheme.BOY", "Guy")
    else -> environmentLabel(environment)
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
