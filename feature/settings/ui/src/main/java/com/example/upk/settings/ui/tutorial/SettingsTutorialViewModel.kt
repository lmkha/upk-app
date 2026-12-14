package com.example.upk.settings.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.domain.tutorial.TutorialFlowController
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.SettingsIntent
import com.example.upk.settings.ui.SettingsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    val sampleState: SettingsUiState = sampleStateForStep(SettingsTutorialStep.SELECT_DARK),
    val progress: TutorialProgress? = null,
    val canGoBack: Boolean = false,
    val isFinalStep: Boolean = false,
)

sealed interface SettingsTutorialIntent {
    data class SettingsAction(
        val intent: SettingsIntent,
    ) : SettingsTutorialIntent

    data object BackClicked : SettingsTutorialIntent

    data object NextClicked : SettingsTutorialIntent

    data object PreviousClicked : SettingsTutorialIntent

    data object SkipClicked : SettingsTutorialIntent

    data object ExitAnimationFinished : SettingsTutorialIntent
}

@HiltViewModel
class SettingsTutorialViewModel @Inject constructor(
    private val flowController: TutorialFlowController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsTutorialUiState())
    val uiState: StateFlow<SettingsTutorialUiState> = _uiState.asStateFlow()

    init {
        observeSegment()
    }

    fun onIntent(intent: SettingsTutorialIntent) {
        when (intent) {
            is SettingsTutorialIntent.SettingsAction -> handleSettingsAction(intent.intent)
            SettingsTutorialIntent.BackClicked -> handleBackClicked()
            SettingsTutorialIntent.NextClicked -> flowController.next(SettingsTutorialSegment.id)
            SettingsTutorialIntent.PreviousClicked -> flowController.previous(SettingsTutorialSegment.id)
            SettingsTutorialIntent.SkipClicked -> flowController.skip(SettingsTutorialSegment.id)
            SettingsTutorialIntent.ExitAnimationFinished -> {
                flowController.onExitAnimationFinished(SettingsTutorialSegment.id)
            }
        }
    }

    private fun observeSegment() {
        viewModelScope.launch {
            flowController.observeSegment(SettingsTutorialSegment.id)
                .distinctUntilChanged()
                .collect { snapshot ->
                    when (snapshot) {
                        is TutorialSegmentSnapshot.Active -> showStep(snapshot)
                        TutorialSegmentSnapshot.Exiting -> clearActiveStep()
                        TutorialSegmentSnapshot.Inactive -> clearActiveStep()
                    }
                }
        }
    }

    private fun showStep(snapshot: TutorialSegmentSnapshot.Active) {
        val step = SettingsTutorialStep.entries.getOrNull(snapshot.stepIndex)
        if (step == null) {
            clearActiveStep()
            return
        }
        val progress = TutorialProgress(
            currentStep = snapshot.currentGlobalStep,
            totalSteps = snapshot.totalSteps,
        )
        _uiState.update { state ->
            val nextSampleState = if (step == state.activeStep) {
                state.sampleState
            } else {
                sampleStateForStep(step)
            }
            state.copy(
                activeStep = step,
                sampleState = nextSampleState,
                progress = progress,
                canGoBack = snapshot.canGoBack,
                isFinalStep = snapshot.isFinalStep,
            )
        }
    }

    private fun clearActiveStep() {
        _uiState.update { state ->
            state.copy(
                activeStep = null,
                progress = null,
                canGoBack = false,
                isFinalStep = false,
            )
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
        val currentStep = _uiState.value.activeStep ?: return
        val matchesCurrentStep = when (currentStep) {
            SettingsTutorialStep.SELECT_DARK -> themeMode == ThemeMode.DARK
            SettingsTutorialStep.SELECT_LIGHT -> themeMode == ThemeMode.LIGHT
            SettingsTutorialStep.SELECT_SYSTEM -> themeMode == ThemeMode.SYSTEM
            SettingsTutorialStep.TAP_BACK -> false
        }
        if (matchesCurrentStep) {
            flowController.next(SettingsTutorialSegment.id)
        } else {
            _uiState.update { state ->
                state.copy(sampleState = state.sampleState.copy(themeMode = themeMode))
            }
        }
    }

    private fun handleBackClicked() {
        if (_uiState.value.activeStep == SettingsTutorialStep.TAP_BACK) {
            flowController.next(SettingsTutorialSegment.id)
        }
    }
}
