package com.example.upk.settings.ui.tutorial

import androidx.lifecycle.ViewModel
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.SettingsIntent
import com.example.upk.settings.ui.SettingsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class SettingsTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    SELECT_DARK(SettingsTutorialTarget.DARK_OPTION),
    SELECT_LIGHT(SettingsTutorialTarget.LIGHT_OPTION),
    SELECT_SYSTEM(SettingsTutorialTarget.SYSTEM_OPTION),
    TAP_BACK(SettingsTutorialTarget.BACK_BUTTON),
}

internal fun sampleStateForStep(step: SettingsTutorialStep): SettingsUiState = SettingsUiState(
    themeMode = when (step) {
        SettingsTutorialStep.SELECT_DARK -> ThemeMode.SYSTEM
        SettingsTutorialStep.SELECT_LIGHT -> ThemeMode.DARK
        SettingsTutorialStep.SELECT_SYSTEM -> ThemeMode.LIGHT
        SettingsTutorialStep.TAP_BACK -> ThemeMode.SYSTEM
    },
    isLoading = false,
)

data class SettingsTutorialUiState(
    val activeStep: SettingsTutorialStep? = null,
    val lastActiveStep: SettingsTutorialStep = SettingsTutorialStep.SELECT_DARK,
    val sampleState: SettingsUiState = sampleStateForStep(SettingsTutorialStep.SELECT_DARK),
    val pendingAdvance: Boolean = false,
)

sealed interface SettingsTutorialIntent {
    data class StepChanged(
        val step: SettingsTutorialStep?,
    ) : SettingsTutorialIntent

    data class SettingsAction(
        val intent: SettingsIntent,
    ) : SettingsTutorialIntent

    data object BackClicked : SettingsTutorialIntent

    data object AdvanceConsumed : SettingsTutorialIntent
}

@HiltViewModel
class SettingsTutorialViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsTutorialUiState())
    val uiState: StateFlow<SettingsTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: SettingsTutorialIntent) {
        when (intent) {
            is SettingsTutorialIntent.StepChanged -> handleStepChanged(intent.step)
            is SettingsTutorialIntent.SettingsAction -> handleSettingsAction(intent.intent)
            SettingsTutorialIntent.BackClicked -> handleBackClicked()
            SettingsTutorialIntent.AdvanceConsumed -> {
                _uiState.update { it.copy(pendingAdvance = false) }
            }
        }
    }

    private fun handleStepChanged(step: SettingsTutorialStep?) {
        _uiState.update { state ->
            when (step) {
                state.activeStep -> state
                null -> state.copy(activeStep = null)
                else -> state.copy(
                    activeStep = step,
                    lastActiveStep = step,
                    sampleState = sampleStateForStep(step),
                )
            }
        }
    }

    private fun handleSettingsAction(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.ThemeModeSelected -> selectTheme(intent.themeMode)
            SettingsIntent.ErrorMessageDismissed,
            SettingsIntent.TutorialAutoLaunchConsumed,
            -> Unit
        }
    }

    private fun selectTheme(themeMode: ThemeMode) {
        _uiState.update { state ->
            val currentStep = state.activeStep ?: return@update state
            val matchesCurrentStep = when (currentStep) {
                SettingsTutorialStep.SELECT_DARK -> themeMode == ThemeMode.DARK
                SettingsTutorialStep.SELECT_LIGHT -> themeMode == ThemeMode.LIGHT
                SettingsTutorialStep.SELECT_SYSTEM -> themeMode == ThemeMode.SYSTEM
                SettingsTutorialStep.TAP_BACK -> false
            }
            if (matchesCurrentStep) {
                state.copy(pendingAdvance = true)
            } else {
                state.copy(sampleState = state.sampleState.copy(themeMode = themeMode))
            }
        }
    }

    private fun handleBackClicked() {
        _uiState.update { state ->
            if (state.activeStep == SettingsTutorialStep.TAP_BACK) {
                state.copy(pendingAdvance = true)
            } else {
                state
            }
        }
    }
}
