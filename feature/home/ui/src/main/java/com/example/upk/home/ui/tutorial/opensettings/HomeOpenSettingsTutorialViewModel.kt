package com.example.upk.home.ui.tutorial.opensettings

import androidx.lifecycle.ViewModel
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.home.ui.tutorial.HomeTutorialTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class HomeOpenSettingsTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    OPEN_SETTINGS(HomeTutorialTarget.OPEN_SETTINGS_BUTTON),
}

data class HomeOpenSettingsTutorialUiState(
    val activeStep: HomeOpenSettingsTutorialStep? = null,
    val pendingAdvance: Boolean = false,
)

sealed interface HomeOpenSettingsTutorialIntent {
    data class StepChanged(
        val step: HomeOpenSettingsTutorialStep?,
    ) : HomeOpenSettingsTutorialIntent

    data object OpenSettingsClicked : HomeOpenSettingsTutorialIntent

    data object AdvanceConsumed : HomeOpenSettingsTutorialIntent
}

@HiltViewModel
class HomeOpenSettingsTutorialViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(HomeOpenSettingsTutorialUiState())
    val uiState: StateFlow<HomeOpenSettingsTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: HomeOpenSettingsTutorialIntent) {
        when (intent) {
            is HomeOpenSettingsTutorialIntent.StepChanged -> handleStepChanged(intent.step)
            HomeOpenSettingsTutorialIntent.OpenSettingsClicked -> handleOpenSettingsClicked()
            HomeOpenSettingsTutorialIntent.AdvanceConsumed -> {
                _uiState.update { it.copy(pendingAdvance = false) }
            }
        }
    }

    private fun handleStepChanged(step: HomeOpenSettingsTutorialStep?) {
        _uiState.update { state ->
            if (step == state.activeStep) {
                state
            } else {
                state.copy(activeStep = step)
            }
        }
    }

    private fun handleOpenSettingsClicked() {
        _uiState.update { state ->
            if (state.activeStep == HomeOpenSettingsTutorialStep.OPEN_SETTINGS) {
                state.copy(pendingAdvance = true)
            } else {
                state
            }
        }
    }
}
