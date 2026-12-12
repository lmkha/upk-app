package com.example.upk.settings.ui.tutorial

import androidx.lifecycle.ViewModel
import com.example.upk.core.domain.tutorial.TutorialSegmentExit
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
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

data class SettingsTutorialUiState(
    val sampleState: SettingsUiState = SettingsUiState(
        themeMode = ThemeMode.SYSTEM,
        isLoading = false,
    ),
    val currentStep: SettingsTutorialStep? = SettingsTutorialStep.SELECT_DARK,
    val canGoBackToPreviousSegment: Boolean = false,
    val exit: TutorialSegmentExit? = null,
) {
    val currentStepIndex: Int?
        get() = currentStep?.ordinal

    val canGoBack: Boolean
        get() = currentStep != null && (currentStep.ordinal > 0 || canGoBackToPreviousSegment)
}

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

    private val _uiState = MutableStateFlow(
        SettingsTutorialUiState(
            currentStep = if (startAtLastStep) {
                SettingsTutorialStep.entries.last()
            } else {
                SettingsTutorialStep.SELECT_DARK
            },
            canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        ),
    )
    val uiState: StateFlow<SettingsTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: SettingsTutorialIntent) {
        when (intent) {
            is SettingsTutorialIntent.SettingsAction -> handleSettingsAction(intent.intent)
            SettingsTutorialIntent.BackClicked -> handleBackClicked()
            SettingsTutorialIntent.NextClicked -> handleNextClicked()
            SettingsTutorialIntent.PreviousClicked -> handlePreviousClicked()
            SettingsTutorialIntent.SkipClicked -> emitExit(TutorialSegmentExit.SKIPPED)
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
        val currentStep = _uiState.value.currentStep ?: return
        _uiState.update { state ->
            state.copy(
                sampleState = state.sampleState.copy(themeMode = themeMode),
            )
        }

        val matchesCurrentStep = when (currentStep) {
            SettingsTutorialStep.SELECT_DARK -> themeMode == ThemeMode.DARK
            SettingsTutorialStep.SELECT_LIGHT -> themeMode == ThemeMode.LIGHT
            SettingsTutorialStep.SELECT_SYSTEM -> themeMode == ThemeMode.SYSTEM
            SettingsTutorialStep.TAP_BACK -> false
        }
        if (matchesCurrentStep) {
            advance(currentStep)
        }
    }

    private fun handleBackClicked() {
        val currentStep = _uiState.value.currentStep ?: return
        if (currentStep == SettingsTutorialStep.TAP_BACK) {
            advance(currentStep)
        }
    }

    private fun handleNextClicked() {
        val currentStep = _uiState.value.currentStep ?: return
        when (currentStep) {
            SettingsTutorialStep.SELECT_DARK -> selectTheme(ThemeMode.DARK)
            SettingsTutorialStep.SELECT_LIGHT -> selectTheme(ThemeMode.LIGHT)
            SettingsTutorialStep.SELECT_SYSTEM -> selectTheme(ThemeMode.SYSTEM)
            SettingsTutorialStep.TAP_BACK -> advance(currentStep)
        }
    }

    private fun handlePreviousClicked() {
        if (_uiState.value.exit != null) return
        val currentStep = _uiState.value.currentStep ?: return
        when (currentStep) {
            SettingsTutorialStep.TAP_BACK -> stepBackTo(
                step = SettingsTutorialStep.SELECT_SYSTEM,
                themeMode = ThemeMode.LIGHT,
            )
            SettingsTutorialStep.SELECT_SYSTEM -> stepBackTo(
                step = SettingsTutorialStep.SELECT_LIGHT,
                themeMode = ThemeMode.DARK,
            )
            SettingsTutorialStep.SELECT_LIGHT -> stepBackTo(
                step = SettingsTutorialStep.SELECT_DARK,
                themeMode = ThemeMode.SYSTEM,
            )
            SettingsTutorialStep.SELECT_DARK -> {
                if (_uiState.value.canGoBackToPreviousSegment) {
                    emitExit(TutorialSegmentExit.PREVIOUS)
                }
            }
        }
    }

    private fun stepBackTo(
        step: SettingsTutorialStep,
        themeMode: ThemeMode,
    ) {
        _uiState.update { state ->
            state.copy(
                sampleState = state.sampleState.copy(themeMode = themeMode),
                currentStep = step,
            )
        }
    }

    private fun advance(step: SettingsTutorialStep) {
        val nextStep = when (step) {
            SettingsTutorialStep.SELECT_DARK -> SettingsTutorialStep.SELECT_LIGHT
            SettingsTutorialStep.SELECT_LIGHT -> SettingsTutorialStep.SELECT_SYSTEM
            SettingsTutorialStep.SELECT_SYSTEM -> SettingsTutorialStep.TAP_BACK
            SettingsTutorialStep.TAP_BACK -> null
        }
        if (nextStep == null) {
            emitExit(TutorialSegmentExit.COMPLETED)
        } else {
            _uiState.update { it.copy(currentStep = nextStep) }
        }
    }

    private fun emitExit(exit: TutorialSegmentExit) {
        if (_uiState.value.exit != null) return
        _uiState.update {
            it.copy(
                currentStep = null,
                exit = exit,
            )
        }
    }
}
