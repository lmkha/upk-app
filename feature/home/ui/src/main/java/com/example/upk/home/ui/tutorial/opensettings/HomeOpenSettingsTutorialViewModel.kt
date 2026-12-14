package com.example.upk.home.ui.tutorial.opensettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.domain.tutorial.TutorialFlowController
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.home.ui.tutorial.HomeTutorialTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class HomeOpenSettingsTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    OPEN_SETTINGS(HomeTutorialTarget.OPEN_SETTINGS_BUTTON),
}

data class HomeOpenSettingsTutorialUiState(
    val activeStep: HomeOpenSettingsTutorialStep? = null,
    val progress: TutorialProgress? = null,
    val canGoBack: Boolean = false,
    val isFinalStep: Boolean = false,
)

sealed interface HomeOpenSettingsTutorialIntent {
    data object OpenSettingsClicked : HomeOpenSettingsTutorialIntent

    data object NextClicked : HomeOpenSettingsTutorialIntent

    data object PreviousClicked : HomeOpenSettingsTutorialIntent

    data object SkipClicked : HomeOpenSettingsTutorialIntent

    data object ExitAnimationFinished : HomeOpenSettingsTutorialIntent
}

@HiltViewModel
class HomeOpenSettingsTutorialViewModel @Inject constructor(
    private val flowController: TutorialFlowController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeOpenSettingsTutorialUiState())
    val uiState: StateFlow<HomeOpenSettingsTutorialUiState> = _uiState.asStateFlow()

    init {
        observeSegment()
    }

    fun onIntent(intent: HomeOpenSettingsTutorialIntent) {
        when (intent) {
            HomeOpenSettingsTutorialIntent.OpenSettingsClicked -> handleOpenSettingsClicked()
            HomeOpenSettingsTutorialIntent.NextClicked -> {
                flowController.next(HomeOpenSettingsTutorialSegment.id)
            }
            HomeOpenSettingsTutorialIntent.PreviousClicked -> {
                flowController.previous(HomeOpenSettingsTutorialSegment.id)
            }
            HomeOpenSettingsTutorialIntent.SkipClicked -> {
                flowController.skip(HomeOpenSettingsTutorialSegment.id)
            }
            HomeOpenSettingsTutorialIntent.ExitAnimationFinished -> {
                flowController.onExitAnimationFinished(HomeOpenSettingsTutorialSegment.id)
            }
        }
    }

    private fun observeSegment() {
        viewModelScope.launch {
            flowController.observeSegment(HomeOpenSettingsTutorialSegment.id)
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
        val step = HomeOpenSettingsTutorialStep.entries.getOrNull(snapshot.stepIndex)
        if (step == null) {
            clearActiveStep()
            return
        }
        val progress = TutorialProgress(
            currentStep = snapshot.currentGlobalStep,
            totalSteps = snapshot.totalSteps,
        )
        _uiState.update { state ->
            state.copy(
                activeStep = step,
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

    private fun handleOpenSettingsClicked() {
        if (_uiState.value.activeStep == HomeOpenSettingsTutorialStep.OPEN_SETTINGS) {
            flowController.next(HomeOpenSettingsTutorialSegment.id)
        }
    }
}
