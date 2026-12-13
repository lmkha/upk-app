package com.example.upk.settings.ui.tutorial

import androidx.lifecycle.ViewModel
import com.example.upk.core.domain.tutorial.TutorialSegmentState
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialSegmentStepMachine
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.SettingsIntent
import com.example.upk.settings.ui.SettingsUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SettingsTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    SELECT_DARK(SettingsTutorialTarget.DARK_OPTION),
    SELECT_LIGHT(SettingsTutorialTarget.LIGHT_OPTION),
    SELECT_SYSTEM(SettingsTutorialTarget.SYSTEM_OPTION),
    TAP_BACK(SettingsTutorialTarget.BACK_BUTTON),
}

val SETTINGS_TUTORIAL_STEP_COUNT: Int = SettingsTutorialStep.entries.size

internal fun sampleStateForStep(step: SettingsTutorialStep): SettingsUiState = SettingsUiState(
    themeMode = when (step) {
        SettingsTutorialStep.SELECT_DARK -> ThemeMode.SYSTEM
        SettingsTutorialStep.SELECT_LIGHT -> ThemeMode.DARK
        SettingsTutorialStep.SELECT_SYSTEM -> ThemeMode.LIGHT
        SettingsTutorialStep.TAP_BACK -> ThemeMode.SYSTEM
    },
    isLoading = false,
)

typealias SettingsTutorialUiState =
    TutorialSegmentState<SettingsTutorialStep, SettingsUiState>

sealed interface SettingsTutorialIntent {
    data class SettingsAction(val intent: SettingsIntent) : SettingsTutorialIntent
    data object BackClicked : SettingsTutorialIntent
    data object NextClicked : SettingsTutorialIntent
    data object PreviousClicked : SettingsTutorialIntent
    data object SkipClicked : SettingsTutorialIntent
}

@HiltViewModel(assistedFactory = SettingsTutorialViewModel.Factory::class)
class SettingsTutorialViewModel @AssistedInject constructor(
    @Assisted("startAtLastStep") startAtLastStep: Boolean,
    @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("startAtLastStep") startAtLastStep: Boolean,
            @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean,
        ): SettingsTutorialViewModel
    }

    private val stepMachine = TutorialSegmentStepMachine(
        steps = SettingsTutorialStep.entries,
        canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        stateForStep = ::sampleStateForStep,
    )

    private val _uiState = MutableStateFlow(
        stepMachine.initialState(startAtLastStep = startAtLastStep),
    )
    val uiState: StateFlow<SettingsTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: SettingsTutorialIntent) {
        when (intent) {
            is SettingsTutorialIntent.SettingsAction -> handleSettingsAction(intent.intent)
            SettingsTutorialIntent.BackClicked -> handleBackClicked()
            SettingsTutorialIntent.NextClicked -> _uiState.update(stepMachine::advance)
            SettingsTutorialIntent.PreviousClicked -> _uiState.update(stepMachine::previous)
            SettingsTutorialIntent.SkipClicked -> _uiState.update(stepMachine::skip)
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
            val currentStep = state.currentStep ?: return@update state
            val matchesCurrentStep = when (currentStep) {
                SettingsTutorialStep.SELECT_DARK -> themeMode == ThemeMode.DARK
                SettingsTutorialStep.SELECT_LIGHT -> themeMode == ThemeMode.LIGHT
                SettingsTutorialStep.SELECT_SYSTEM -> themeMode == ThemeMode.SYSTEM
                SettingsTutorialStep.TAP_BACK -> false
            }
            if (matchesCurrentStep) {
                stepMachine.advance(state)
            } else {
                stepMachine.updateSampleState(state) { it.copy(themeMode = themeMode) }
            }
        }
    }

    private fun handleBackClicked() {
        _uiState.update { state ->
            if (state.currentStep == SettingsTutorialStep.TAP_BACK) {
                stepMachine.advance(state)
            } else {
                state
            }
        }
    }
}
