package com.health.lifeplus.ui.hello

import androidx.lifecycle.ViewModel
import com.health.lifeplus.domain.helloMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HelloUiState(
    val message: String,
)

@HiltViewModel
class HelloViewModel @Inject constructor() : ViewModel() {
    private val state = MutableStateFlow(HelloUiState(message = helloMessage()))
    val uiState: StateFlow<HelloUiState> = state.asStateFlow()
}
