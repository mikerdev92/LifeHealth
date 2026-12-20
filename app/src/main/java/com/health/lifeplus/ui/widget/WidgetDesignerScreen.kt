package com.health.lifeplus.ui.widget

import com.health.lifeplus.ui.components.frostedGlass
import com.health.lifeplus.ui.components.ThumbnailImage
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.draw.alpha
import com.health.lifeplus.ui.components.OnScreen
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.AppEnvironment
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
    val pinScope = androidx.compose.runtime.rememberCoroutineScope()
    // What the live preview draws, kept so "Add to Home screen" can send that same picture.
    val previewLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    // Last picture of the live preview taken while it was on screen, and the design it shows.
    val previewShot = remember { PreviewShot() }
    val ambientChoice = com.health.lifeplus.ui.theme.LocalAmbientChoice.current
    val effectsLevel = com.health.lifeplus.ui.theme.LocalEffectsLevel.current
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

            // One panel per section, built only near the screen. As a single panel the length of
            // the page, its glass was redrawn in full on every scrolled frame.
            DesignerSection(R.string.widget_preview, height = 320.dp, eager = true) {
                WidgetPreviewCard(state, previewLayer, previewShot)
            }
            DesignerSection(R.string.widget_layout, height = 110.dp, eager = true) {
                FullWidthChoices(
                    listOf(
                        WidgetLayoutSize.LARGE to "4×4",
                        WidgetLayoutSize.MEDIUM to "4×2",
                        WidgetLayoutSize.SMALL to "2×2",
                    ).map { (size, label) ->
                        WidthChoice(label, state.layoutSize == size) { viewModel.setLayout(size) }
                    },
                )
            }
            DesignerSection(R.string.widget_style, height = 110.dp) {
                // Low effects have no glass: the widget is always Solid, so the choice is locked.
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
            }
            DesignerSection(R.string.widget_theme, height = 190.dp) {
                WidgetThemeRow(selected = state.environment, onSelect = viewModel::setEnvironment)
            }
            DesignerSection(R.string.widget_opacity, height = 110.dp) {
                FullWidthChoices(
                    listOf(60, 75, 88, 100).map { value ->
                        WidthChoice("$value%", state.opacityPercent == value) { viewModel.setOpacity(value) }
                    },
                )
            }
            DesignerSection(R.string.widget_display, height = 210.dp) {
                CheckGroup(
                    radio = false,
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
            }
            DesignerSection(R.string.widget_emergency, height = 200.dp) {
                EmergencyCallEditor(
                    enabled = state.emergencyEnabled,
                    numbers = state.emergencyNumbers,
                    onToggle = { viewModel.setEmergencyEnabled(!state.emergencyEnabled) },
                    onAdd = viewModel::addEmergencyNumber,
                    onRemove = viewModel::removeEmergencyNumber,
                )
            }
            DesignerSection(R.string.widget_profile, height = 160.dp) {
                CheckGroup(
                    radio = true,
                    options = listOf(
                        CheckOption(stringResource(R.string.widget_profile_active), state.followActiveProfile) {
                            viewModel.setFollowActiveProfile(true)
                        },
                        CheckOption(stringResource(R.string.widget_profile_fixed), !state.followActiveProfile) {
                            viewModel.setFollowActiveProfile(false)
                        },
                    ),
                )
            }
            DesignerSection(R.string.widget_items, height = (100 + 70 * state.items.size).dp) {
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
            DesignerSection(R.string.widget_how_title, height = 180.dp) {
                LifeText(
                    stringResource(R.string.widget_how_body),
                    LifePlusType.caption,
                    muted = true,
                )
                if (canPin) {
                    CompactChip(
                        label = stringResource(R.string.widget_add_home),
                        filled = false,
                        onClick = {
                            val design = designerRenderState(state, ambientChoice, effectsLevel)
                            pinScope.launch { requestPinWidget(context, previewLayer, previewShot, design) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true,
                    )
                }
            }
        }
    }
}

/** A titled glass panel of the designer; [height] holds its place until it is first built. */
@Composable
private fun DesignerSection(
    title: Int,
    height: Dp,
    eager: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    OnScreen(placeholderHeight = height, eager = eager) {
        Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(22.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LifeText(stringResource(title), LifePlusType.section)
            content()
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
            OnScreen(
                modifier = Modifier.reorderItem(state, id, corner = 16.dp, highlight = highlight),
                placeholderHeight = 58.dp,
                eager = state.draggingKey == id,
            ) {
                WidgetItemRow(
                    item = item,
                    dragging = state.draggingKey == id,
                    handleModifier = Modifier.reorderHandle(state, id),
                    onToggle = { onToggle(id) },
                )
            }
        }
    }
    items.filter { !it.selected }.forEach { item ->
        key(item.id) {
            OnScreen(placeholderHeight = 58.dp) {
                WidgetItemRow(
                    item = item,
                    dragging = false,
                    handleModifier = Modifier,
                    onToggle = { onToggle(item.id) },
                )
            }
        }
    }
}

@Composable
private fun WidgetItemRow(
    item: DesignerItem,
    dragging: Boolean,
    handleModifier: Modifier,
    onToggle: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    Row(
        Modifier
            .fillMaxWidth()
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

/** Choices on a frosted well: it sits on a glass panel, so it has no glass of its own. */
@Composable
private fun CheckGroup(options: List<CheckOption>, radio: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .frostedGlass(RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            CheckRow(
                label = option.label,
                checked = option.checked,
                radio = radio,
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
                    ThumbnailImage(
                        environmentBackgroundRes(environment),
                        side = 92.dp,
                        contentDescription = themeLabel(environment),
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
private fun WidgetPreviewCard(
    state: WidgetDesignerState,
    layer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    shot: PreviewShot,
) {
    val ambientChoice = com.health.lifeplus.ui.theme.LocalAmbientChoice.current
    val effectsLevel = com.health.lifeplus.ui.theme.LocalEffectsLevel.current
    // Built once per setting/data change; the preview animates without rebuilding it.
    val renderState = remember(state, ambientChoice, effectsLevel) { designerRenderState(state, ambientChoice, effectsLevel) }
    // Keep a picture of each design while it is on screen (taken on a worker thread after it
    // has drawn), so "Add to Home screen" has one even when the preview is scrolled away.
    LaunchedEffect(renderState) {
        kotlinx.coroutines.delay(700)
        val bitmap = runCatching { capturePreview(layer) }.getOrNull() ?: return@LaunchedEffect
        shot.bitmap = bitmap
        shot.design = renderState
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Preview the chosen home size; on the Home screen the layout follows the real widget size.
        val (w, h) = com.health.lifeplus.widget.WidgetGeometry.previewSize(state.layoutSize, maxWidth.value)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            WidgetLivePreview(
                renderState,
                widthDp = w,
                heightDp = h,
                // Records each frame into [layer] while drawing it as usual.
                modifier = Modifier.drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                },
            )
        }
    }
}

/** The live preview's last good picture and the design it shows. */
private class PreviewShot {
    @Volatile var bitmap: android.graphics.Bitmap? = null
    @Volatile var design: com.health.lifeplus.widget.WidgetRenderState? = null
}

/** A software copy of what [layer] last drew, or null when it is empty or blank. */
private suspend fun capturePreview(layer: androidx.compose.ui.graphics.layer.GraphicsLayer): android.graphics.Bitmap? {
    if (layer.size.width <= 0 || layer.size.height <= 0) return null
    val bitmap = layer.toImageBitmap().asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
    // A preview scrolled out of the composition records nothing: an all-transparent picture.
    val blank = (0 until 12).all { i ->
        (0 until 12).all { j ->
            android.graphics.Color.alpha(bitmap.getPixel(bitmap.width * (2 * i + 1) / 24, bitmap.height * (2 * j + 1) / 24)) == 0
        }
    }
    return if (blank) null else bitmap
}

/** The widget as the designer's current (possibly unsaved) settings draw it. */
private fun designerRenderState(
    state: WidgetDesignerState,
    ambientChoice: com.health.lifeplus.data.preferences.AmbientEffect,
    effectsLevel: com.health.lifeplus.domain.EffectsLevel,
): com.health.lifeplus.widget.WidgetRenderState =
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
            dateLabel = java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", java.util.Locale.getDefault()),
            ),
            timeLabel = "",
            tip = state.tip,
        )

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
            .frostedGlass(RoundedCornerShape(18.dp))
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

/**
 * Asks the launcher to place the widget. The pin dialog's picture is passed with the request
 * (EXTRA_APPWIDGET_PREVIEW): before Android 15 launchers otherwise show the static, empty
 * preview layout. Where the widget lands (and whether a new page is made when the current
 * one is full) is the launcher's decision; apps cannot choose it.
 */
private suspend fun requestPinWidget(
    context: android.content.Context,
    previewLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    previewShot: PreviewShot,
    design: com.health.lifeplus.widget.WidgetRenderState,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return
    val provider = ComponentName(context, LifePlusWidgetReceiver::class.java)
    val success = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, LifePlusWidgetReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    // The picture in the launcher's dialog follows every designer setting, saved or not:
    // 1. the live preview as drawn now; 2. its last picture taken on screen, if the design is
    //    unchanged since; 3. a picture drawn from the current settings. Never an empty image.
    val live = runCatching { capturePreview(previewLayer) }.getOrNull()
    val shot = live ?: previewShot.bitmap?.takeIf { previewShot.design == design }
    val preview = runCatching {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val picture = shot ?: com.health.lifeplus.widget.WidgetPickerPreview.renderBitmap(context.applicationContext, design)
            com.health.lifeplus.widget.WidgetPickerPreview.previewViews(context, picture)
        }
    }.getOrNull()
    val extras = preview?.let { views ->
        android.os.Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, views) }
    }
    manager.requestPinAppWidget(provider, extras, success)
}
