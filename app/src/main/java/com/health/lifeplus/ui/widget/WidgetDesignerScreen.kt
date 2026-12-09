package com.health.lifeplus.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.data.preferences.LifePalette
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.dashboard.CompactChip
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.SettingsPageHeader
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.ui.theme.isDarkUi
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetLayoutSize.entries.forEach { size ->
                        CompactChip(
                            label = sizeLabel(size),
                            filled = state.layoutSize == size,
                            onClick = { viewModel.setLayout(size) },
                            compact = true,
                        )
                    }
                }

                LifeText(stringResource(R.string.widget_style), LifePlusType.section)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetSurfaceStyle.entries.forEach { style ->
                        CompactChip(
                            label = styleLabel(style),
                            filled = state.style == style,
                            onClick = { viewModel.setStyle(style) },
                            compact = true,
                        )
                    }
                }

                LifeText(stringResource(R.string.widget_theme), LifePlusType.section)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifePalette.entries.forEach { palette ->
                        CompactChip(
                            label = paletteLabel(palette),
                            filled = state.palette == palette,
                            onClick = { viewModel.setPalette(palette) },
                            compact = true,
                        )
                    }
                }

                LifeText(stringResource(R.string.widget_opacity), LifePlusType.section)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 75, 88, 100).forEach { value ->
                        CompactChip(
                            label = "$value%",
                            filled = state.opacityPercent == value,
                            onClick = { viewModel.setOpacity(value) },
                            compact = true,
                        )
                    }
                }

                LifeText(stringResource(R.string.widget_display), LifePlusType.section)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip(
                        label = stringResource(R.string.widget_toggle_progress),
                        filled = state.showProgress,
                        onClick = { viewModel.setShowProgress(!state.showProgress) },
                        compact = true,
                    )
                    CompactChip(
                        label = stringResource(R.string.widget_toggle_date),
                        filled = state.showDate,
                        onClick = { viewModel.setShowDate(!state.showDate) },
                        compact = true,
                    )
                    CompactChip(
                        label = stringResource(R.string.widget_toggle_actions),
                        filled = state.showActions,
                        onClick = { viewModel.setShowActions(!state.showActions) },
                        compact = true,
                    )
                }

                LifeText(stringResource(R.string.widget_profile), LifePlusType.section)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip(
                        label = stringResource(R.string.widget_profile_active),
                        filled = state.followActiveProfile,
                        onClick = { viewModel.setFollowActiveProfile(true) },
                        compact = true,
                    )
                    CompactChip(
                        label = stringResource(R.string.widget_profile_fixed),
                        filled = !state.followActiveProfile,
                        onClick = { viewModel.setFollowActiveProfile(false) },
                        compact = true,
                    )
                }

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
                    state.items.forEach { item ->
                        WidgetItemRow(
                            item = item,
                            onToggle = { viewModel.toggleItem(item.id) },
                            onMoveUp = { viewModel.moveItemUp(item.id) },
                            onMoveDown = { viewModel.moveItemDown(item.id) },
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
private fun WidgetItemRow(
    item: DesignerItem,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val colors = LocalLifePlusColors.current
    val dark = colors.isDarkUi()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) Color(0xFF2A2440) else Color.White.copy(alpha = 0.55f))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            LifeText(item.title, LifePlusType.label)
            LifeText(
                if (item.selected) {
                    stringResource(R.string.widget_item_on)
                } else {
                    stringResource(R.string.widget_item_off)
                },
                LifePlusType.caption,
                color = if (item.selected) colors.sun else colors.muted,
            )
        }
        if (item.selected) {
            CompactChip(label = "↑", filled = false, onClick = onMoveUp, compact = true)
            CompactChip(label = "↓", filled = false, onClick = onMoveDown, compact = true)
        }
        CompactChip(
            label = if (item.selected) {
                stringResource(R.string.widget_remove)
            } else {
                stringResource(R.string.widget_add)
            },
            filled = item.selected,
            onClick = onToggle,
            compact = true,
        )
    }
}

@Composable
private fun WidgetPreviewCard(state: WidgetDesignerState) {
    val colors = LocalLifePlusColors.current
    val height = when (state.layoutSize) {
        WidgetLayoutSize.SMALL -> 108.dp
        WidgetLayoutSize.MEDIUM -> 168.dp
        WidgetLayoutSize.LARGE -> 228.dp
    }
    val alpha = state.opacityPercent / 100f
    val previewBg = previewBackground(state.palette, state.style, alpha)
    val ink = previewInk(state.palette)
    val muted = ink.copy(alpha = 0.72f)
    val accent = previewAccent(state.palette)
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(previewBg)
            .border(1.dp, colors.glassBorder, shape)
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LifeText(
                stringResource(R.string.app_name),
                LifePlusType.section,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            if (state.showDate) {
                LifeText("Today", LifePlusType.caption, color = muted)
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
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LifeText(
                            item.title,
                            LifePlusType.caption,
                            color = ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.showActions) {
                            LifeText("−  +", LifePlusType.caption, color = muted)
                        }
                    }
                    if (state.showProgress) {
                        val progress = ((index + 1) * 0.22f).coerceIn(0.15f, 0.95f)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(muted.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(progress)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent),
                            )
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

private fun previewBackground(palette: LifePalette, style: WidgetSurfaceStyle, alpha: Float): Color {
    val base = when (palette) {
        LifePalette.SUNSET -> Color(0xFFFFF6EC)
        LifePalette.TWILIGHT -> Color(0xFFF3EEFF)
        LifePalette.FOREST -> Color(0xFFEEF7F0)
        LifePalette.OCEAN -> Color(0xFFEEF5FB)
        LifePalette.AURORA -> Color(0xFFF4F0FF)
    }
    return when (style) {
        WidgetSurfaceStyle.GLASS -> base.copy(alpha = alpha)
        WidgetSurfaceStyle.SOFT -> base.copy(alpha = alpha * 0.95f)
        WidgetSurfaceStyle.SOLID -> base.copy(alpha = alpha)
    }
}

private fun previewInk(palette: LifePalette): Color = when (palette) {
    LifePalette.SUNSET -> Color(0xFF3A261C)
    LifePalette.TWILIGHT -> Color(0xFF2A2140)
    LifePalette.FOREST -> Color(0xFF1F3326)
    LifePalette.OCEAN -> Color(0xFF1C2E3A)
    LifePalette.AURORA -> Color(0xFF252038)
}

private fun previewAccent(palette: LifePalette): Color = when (palette) {
    LifePalette.SUNSET -> Color(0xFFE8A87C)
    LifePalette.TWILIGHT -> Color(0xFF9B8CDB)
    LifePalette.FOREST -> Color(0xFF6FAF8A)
    LifePalette.OCEAN -> Color(0xFF6BA3C9)
    LifePalette.AURORA -> Color(0xFF88C0D0)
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

@Composable
private fun paletteLabel(palette: LifePalette): String = when (palette) {
    LifePalette.SUNSET -> stringResource(R.string.palette_sunset)
    LifePalette.TWILIGHT -> stringResource(R.string.palette_twilight)
    LifePalette.FOREST -> stringResource(R.string.palette_forest)
    LifePalette.OCEAN -> stringResource(R.string.palette_ocean)
    LifePalette.AURORA -> stringResource(R.string.palette_aurora)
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
