package com.health.lifeplus.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.lifeplus.ui.onboarding.ProfileForm

@Composable
fun ProfileEditScreen(
    onBack: () -> Unit,
    viewModel: ProfileEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.step) {
        viewModel.ensureStepDefaults()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        ProfileForm(
            state = state,
            onBack = { if (state.step == 0) onBack() else viewModel.back() },
            onNext = { viewModel.next(onBack) },
            onName = viewModel::setName,
            onGender = viewModel::setGender,
            onHeight = viewModel::setHeightCm,
            onWeight = viewModel::setWeightKg,
            onBlood = viewModel::setBlood,
            onBirthYear = viewModel::setBirthYear,
            onBirthMonth = viewModel::setBirthMonth,
            onBirthDay = viewModel::setBirthDay,
        )
    }
}
