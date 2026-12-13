package com.example.upk.home.ui.tutorial.opensettings

import androidx.lifecycle.ViewModel
import com.example.upk.core.domain.tutorial.TutorialSegmentState
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialSegmentStepMachine
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.home.ui.tutorial.HomeTutorialTarget
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class HomeOpenSettingsTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    OPEN_SETTINGS(HomeTutorialTarget.OPEN_SETTINGS_BUTTON),
}

val HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT: Int = HomeOpenSettingsTutorialStep.entries.size

typealias HomeOpenSettingsTutorialUiState =
    TutorialSegmentState<HomeOpenSettingsTutorialStep, Unit>

sealed interface HomeOpenSettingsTutorialIntent {
    data object OpenSettingsClicked : HomeOpenSettingsTutorialIntent
    data object NextClicked : HomeOpenSettingsTutorialIntent
    data object PreviousClicked : HomeOpenSettingsTutorialIntent
    data object SkipClicked : HomeOpenSettingsTutorialIntent
}

@HiltViewModel(assistedFactory = HomeOpenSettingsTutorialViewModel.Factory::class)
class HomeOpenSettingsTutorialViewModel @AssistedInject constructor(
    @Assisted("startAtLastStep") startAtLastStep: Boolean,
    @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("startAtLastStep") startAtLastStep: Boolean,
            @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean,
        ): HomeOpenSettingsTutorialViewModel
    }

    private val stepMachine = TutorialSegmentStepMachine(
        steps = HomeOpenSettingsTutorialStep.entries,
        canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        stateForStep = {},
    )

    private val _uiState = MutableStateFlow(
        stepMachine.initialState(startAtLastStep = startAtLastStep),
    )
    val uiState: StateFlow<HomeOpenSettingsTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: HomeOpenSettingsTutorialIntent) {
        when (intent) {
            HomeOpenSettingsTutorialIntent.OpenSettingsClicked,
            HomeOpenSettingsTutorialIntent.NextClicked,
            -> _uiState.update(stepMachine::advance)
            HomeOpenSettingsTutorialIntent.PreviousClicked -> _uiState.update(stepMachine::previous)
            HomeOpenSettingsTutorialIntent.SkipClicked -> _uiState.update(stepMachine::skip)
        }
    }
}
