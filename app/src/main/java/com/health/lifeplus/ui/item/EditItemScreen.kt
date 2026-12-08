package com.health.lifeplus.ui.item

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.health.lifeplus.ui.dashboard.DashboardBarClearance
import com.health.lifeplus.ui.dashboard.PageBackIcon
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun EditItemScreen(
    itemId: Long,
    onBack: () -> Unit,
    viewModel: EditItemViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId) { viewModel.load(itemId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = DashboardBarClearance),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PageBackIcon(onBack)
            LifeText(
                stringResource(R.string.edit_item_title),
                LifePlusType.title,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(stringResource(R.string.edit_item_name), state.title, viewModel::setTitle)
            Field(stringResource(R.string.edit_item_goal), state.goal, viewModel::setGoal)
            Field(stringResource(R.string.edit_item_step), state.step, viewModel::setStep)
            LifeText(stringResource(R.string.edit_item_color), LifePlusType.section)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("water", "coffee", "steps", "sleep", "teal", "coral").forEach { key ->
                    CompactChip(label = key, filled = state.colorKey == key, onClick = { viewModel.setColorKey(key) })
                }
            }
            CompactChip(
                label = if (state.enabled) stringResource(R.string.habit_off_today) else stringResource(R.string.habit_on_today),
                filled = state.enabled,
                onClick = { viewModel.setEnabled(!state.enabled) },
            )
            CompactChip(label = stringResource(R.string.save), filled = true, onClick = { viewModel.save(onBack) })
            CompactChip(label = stringResource(R.string.edit_item_archive), filled = false, onClick = { viewModel.archive(onBack) })
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    LifeText(label, LifePlusType.section)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = LifePlusType.body.copy(color = LocalLifePlusColors.current.ink),
    )
}