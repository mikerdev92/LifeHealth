package com.health.lifeplus.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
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
import com.health.lifeplus.ui.theme.LifePlusType
import com.health.lifeplus.ui.theme.LocalLifePlusColors

@Composable
fun ProfileEditScreen(onBack: () -> Unit, viewModel: ProfileEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalLifePlusColors.current
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactChip(label = stringResource(R.string.back), filled = false, onClick = onBack)
        LifeText(stringResource(R.string.profile_edit_title), LifePlusType.title, modifier = Modifier.padding(vertical = 8.dp))
        Column(Modifier.fillMaxWidth().glassSurface(22.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileField(stringResource(R.string.profile_edit_name), state.name, viewModel::setName)
            ProfileField(stringResource(R.string.profile_edit_gender), state.gender, viewModel::setGender)
            ProfileField(stringResource(R.string.profile_edit_birth), state.birthDate, viewModel::setBirthDate)
            ProfileField(stringResource(R.string.profile_edit_height), state.heightCm, viewModel::setHeight)
            ProfileField(stringResource(R.string.profile_edit_weight), state.weightKg, viewModel::setWeight)
            ProfileField(stringResource(R.string.profile_edit_blood), state.bloodGroup, viewModel::setBlood)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactChip(stringResource(R.string.units_metric), filled = state.metric, onClick = { viewModel.setMetric(true) })
                CompactChip(stringResource(R.string.units_imperial), filled = !state.metric, onClick = { viewModel.setMetric(false) })
            }
            CompactChip(label = stringResource(R.string.save), filled = true, onClick = { viewModel.save(onBack) })
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String, onChange: (String) -> Unit) {
    LifeText(label, LifePlusType.section)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        textStyle = LifePlusType.body.copy(color = LocalLifePlusColors.current.ink),
    )
}