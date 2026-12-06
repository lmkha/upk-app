package com.example.upk.settings.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.SettingsIntent
import com.example.upk.settings.ui.SettingsUiState
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SettingsTutorialStep(
    internal val targetKey: SettingsTutorialTarget,
) {
    SELECT_DARK(SettingsTutorialTarget.DARK_OPTION),
    SELECT_LIGHT(SettingsTutorialTarget.LIGHT_OPTION),
    SELECT_SYSTEM(SettingsTutorialTarget.SYSTEM_OPTION),
    TAP_BACK(SettingsTutorialTarget.BACK_BUTTON),
    OPEN_SETTINGS_FROM_HOME(SettingsTutorialTarget.OPEN_SETTINGS_BUTTON),
}

data class SettingsTutorialUiState(
    val sampleState: SettingsUiState = SettingsUiState(
        themeMode = ThemeMode.SYSTEM,
        isLoading = false,
    ),
    val currentStep: SettingsTutorialStep? = SettingsTutorialStep.SELECT_DARK,
    val isFinished: Boolean = false,
) {
    val isShowingHome: Boolean
        get() = currentStep == SettingsTutorialStep.OPEN_SETTINGS_FROM_HOME
}

sealed interface SettingsTutorialIntent {
    data class SettingsAction(val intent: SettingsIntent) : SettingsTutorialIntent
    data object BackClicked : SettingsTutorialIntent
    data object OpenSettingsClicked : SettingsTutorialIntent
    data object NextClicked : SettingsTutorialIntent
    data object SkipClicked : SettingsTutorialIntent
}

@HiltViewModel
class SettingsTutorialViewModel @Inject constructor(
    private val completeTutorialUseCase: CompleteTutorialUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsTutorialUiState())
    val uiState: StateFlow<SettingsTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: SettingsTutorialIntent) {
        when (intent) {
            is SettingsTutorialIntent.SettingsAction -> handleSettingsAction(intent.intent)
            SettingsTutorialIntent.BackClicked -> handleBackClicked()
            SettingsTutorialIntent.OpenSettingsClicked -> handleOpenSettingsClicked()
            SettingsTutorialIntent.NextClicked -> handleNextClicked()
            SettingsTutorialIntent.SkipClicked -> finishAndPersist()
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
            SettingsTutorialStep.TAP_BACK,
            SettingsTutorialStep.OPEN_SETTINGS_FROM_HOME,
            -> false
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

    private fun handleOpenSettingsClicked() {
        val currentStep = _uiState.value.currentStep ?: return
        if (currentStep == SettingsTutorialStep.OPEN_SETTINGS_FROM_HOME) {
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
            SettingsTutorialStep.OPEN_SETTINGS_FROM_HOME -> advance(currentStep)
        }
    }

    private fun advance(step: SettingsTutorialStep) {
        val nextStep = when (step) {
            SettingsTutorialStep.SELECT_DARK -> SettingsTutorialStep.SELECT_LIGHT
            SettingsTutorialStep.SELECT_LIGHT -> SettingsTutorialStep.SELECT_SYSTEM
            SettingsTutorialStep.SELECT_SYSTEM -> SettingsTutorialStep.TAP_BACK
            SettingsTutorialStep.TAP_BACK -> SettingsTutorialStep.OPEN_SETTINGS_FROM_HOME
            SettingsTutorialStep.OPEN_SETTINGS_FROM_HOME -> null
        }
        if (nextStep == null) {
            finishAndPersist()
        } else {
            _uiState.update { it.copy(currentStep = nextStep) }
        }
    }

    private fun finishAndPersist() {
        if (_uiState.value.isFinished) return
        _uiState.update {
            it.copy(
                currentStep = null,
                isFinished = true,
            )
        }
        viewModelScope.launch {
            try {
                completeTutorialUseCase(TutorialFlow.SETTINGS_APPEARANCE)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Keep tutorial dismissed even if persistence fails.
            }
        }
    }
}
