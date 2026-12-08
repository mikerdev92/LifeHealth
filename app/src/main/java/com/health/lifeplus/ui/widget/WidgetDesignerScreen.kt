package com.health.lifeplus.ui.widget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.R
import com.health.lifeplus.ui.components.LifeText
import com.health.lifeplus.ui.components.glassSurface
import com.health.lifeplus.ui.dashboard.CompactChip
import com.health.lifeplus.ui.dashboard.PageBackIcon
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors
import com.health.lifeplus.widget.WidgetLayoutSize
import com.health.lifeplus.widget.WidgetSurfaceStyle

@Composable
fun WidgetDesignerScreen(
    onBack: () -> Unit,
    viewModel: WidgetDesignerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            PageBackIcon(onBack)
            LifeText(
                stringResource(R.string.widget_designer_title),
                LifePlusType.title,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LifeText(stringResource(R.string.widget_preview), LifePlusType.section)
            WidgetPreviewCard(state)
            LifeText(stringResource(R.string.widget_layout), LifePlusType.section)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetLayoutSize.entries.forEach { size ->
                    CompactChip(
                        label = size.name.lowercase().replaceFirstChar { it.titlecase() },
                        filled = state.layoutSize == size,
                        onClick = { viewModel.setLayout(size) },
                    )
                }
            }
            LifeText(stringResource(R.string.widget_style), LifePlusType.section)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetSurfaceStyle.entries.forEach { style ->
                    CompactChip(
                        label = style.name.lowercase().replaceFirstChar { it.titlecase() },
                        filled = state.style == style,
                        onClick = { viewModel.setStyle(style) },
                    )
                }
            }
            LifeText(stringResource(R.string.widget_items), LifePlusType.section)
            state.items.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleItem(item.id) }
                        .padding(vertical = 6.dp),
                ) {
                    LifeText(item.title, LifePlusType.body, modifier = Modifier.weight(1f))
                    LifeText(
                        if (item.selected) stringResource(R.string.habit_on_today) else stringResource(R.string.habit_off_today),
                        LifePlusType.caption,
                        color = if (item.selected) colors.sun else colors.muted,
                    )
                    if (item.selected) {
                        CompactChip(label = "↑", filled = false, onClick = { viewModel.moveItemUp(item.id) })
                    }
                }
            }
            CompactChip(
                label = stringResource(R.string.save),
                filled = true,
                onClick = { viewModel.save() },
            )
        }
    }
}

@Composable
private fun WidgetPreviewCard(state: WidgetDesignerState) {
    val height = when (state.layoutSize) {
        WidgetLayoutSize.SMALL -> 80.dp
        WidgetLayoutSize.MEDIUM -> 140.dp
        WidgetLayoutSize.LARGE -> 200.dp
    }
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(18.dp)
            .padding(12.dp),
    ) {
        LifeText(stringResource(R.string.app_name), LifePlusType.section)
        val previewItems = state.items.filter { it.selected }.take(
            when (state.layoutSize) {
                WidgetLayoutSize.SMALL -> 2
                WidgetLayoutSize.MEDIUM -> 4
                WidgetLayoutSize.LARGE -> 6
            },
        )
        if (previewItems.isEmpty()) {
            LifeText(stringResource(R.string.quick_empty), LifePlusType.caption, muted = true, modifier = Modifier.padding(top = 6.dp))
        } else {
            previewItems.forEach { item ->
                LifeText("• ${item.title}", LifePlusType.caption, modifier = Modifier.padding(top = 4.dp))
            }
        }
        LifeText(
            stringResource(R.string.widget_preview_size, state.layoutSize.name, state.style.name),
            LifePlusType.caption,
            muted = true,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}