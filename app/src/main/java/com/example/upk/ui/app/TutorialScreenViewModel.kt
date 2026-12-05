package com.example.upk.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.ui.tutorial.TutorialTargetKey
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import com.example.upk.tutorial.domain.usecases.ObserveTutorialCompletedUseCase
import com.example.upk.tutorial.domain.usecases.ResetTutorialsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ColorTutorialTarget : TutorialTargetKey {
    GREEN_BUTTON,
    RED_BUTTON,
    BLUE_BUTTON,
    ORANGE_BUTTON,
}

enum class ColorTutorialStep(val targetKey: ColorTutorialTarget) {
    TAP_GREEN(ColorTutorialTarget.GREEN_BUTTON),
    TAP_RED(ColorTutorialTarget.RED_BUTTON),
    TAP_BLUE(ColorTutorialTarget.BLUE_BUTTON),
    TAP_ORANGE(ColorTutorialTarget.ORANGE_BUTTON),
}

enum class DemoColor(val label: String) {
    GREEN("Green"),
    RED("Red"),
    BLUE("Blue"),
    ORANGE("Orange"),
}

data class ColorDemoUiState(
    val selectedValue: String = "None",
)

sealed interface ColorDemoIntent {
    data class ColorSelected(val color: DemoColor) : ColorDemoIntent
    data object ReplayTutorialClicked : ColorDemoIntent
}

data class TutorialScreenUiState(
    val demoState: ColorDemoUiState = ColorDemoUiState(),
    val currentStep: ColorTutorialStep? = null,
    val isTutorialCompleted: Boolean = false,
)

sealed interface TutorialScreenIntent {
    data class DemoAction(val intent: ColorDemoIntent) : TutorialScreenIntent
    data object NextClicked : TutorialScreenIntent
    data object SkipClicked : TutorialScreenIntent
}

@HiltViewModel
class TutorialScreenViewModel @Inject constructor(
    private val observeTutorialCompleted: ObserveTutorialCompletedUseCase,
    private val completeTutorial: CompleteTutorialUseCase,
    private val resetTutorials: ResetTutorialsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TutorialScreenUiState())
    val uiState: StateFlow<TutorialScreenUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val completed = observeTutorialCompleted(TutorialFlow.COLOR_DEMO).first()
            _uiState.update { state ->
                state.copy(
                    currentStep = if (completed) null else ColorTutorialStep.TAP_GREEN,
                    isTutorialCompleted = completed,
                )
            }
        }
    }

    fun onIntent(intent: TutorialScreenIntent) {
        when (intent) {
            is TutorialScreenIntent.DemoAction -> handleDemoAction(intent.intent)
            TutorialScreenIntent.NextClicked -> handleNextClicked()
            TutorialScreenIntent.SkipClicked -> finishAndPersist()
        }
    }

    private fun handleDemoAction(intent: ColorDemoIntent) {
        when (intent) {
            is ColorDemoIntent.ColorSelected -> selectColor(intent.color)
            ColorDemoIntent.ReplayTutorialClicked -> replayTutorial()
        }
    }

    private fun selectColor(color: DemoColor) {
        val currentStep = _uiState.value.currentStep
        _uiState.update { state ->
            state.copy(
                demoState = state.demoState.copy(selectedValue = color.label),
            )
        }

        val matchesCurrentStep = when (currentStep) {
            ColorTutorialStep.TAP_GREEN -> color == DemoColor.GREEN
            ColorTutorialStep.TAP_RED -> color == DemoColor.RED
            ColorTutorialStep.TAP_BLUE -> color == DemoColor.BLUE
            ColorTutorialStep.TAP_ORANGE -> color == DemoColor.ORANGE
            null -> false
        }
        if (matchesCurrentStep && currentStep != null) {
            advance(currentStep)
        }
    }

    private fun handleNextClicked() {
        val currentStep = _uiState.value.currentStep ?: return
        val sampleColor = when (currentStep) {
            ColorTutorialStep.TAP_GREEN -> DemoColor.GREEN
            ColorTutorialStep.TAP_RED -> DemoColor.RED
            ColorTutorialStep.TAP_BLUE -> DemoColor.BLUE
            ColorTutorialStep.TAP_ORANGE -> DemoColor.ORANGE
        }
        selectColor(sampleColor)
    }

    private fun advance(step: ColorTutorialStep) {
        val nextStep = when (step) {
            ColorTutorialStep.TAP_GREEN -> ColorTutorialStep.TAP_RED
            ColorTutorialStep.TAP_RED -> ColorTutorialStep.TAP_BLUE
            ColorTutorialStep.TAP_BLUE -> ColorTutorialStep.TAP_ORANGE
            ColorTutorialStep.TAP_ORANGE -> null
        }
        if (nextStep == null) {
            finishAndPersist()
        } else {
            _uiState.update { it.copy(currentStep = nextStep) }
        }
    }

    private fun finishAndPersist() {
        _uiState.update {
            it.copy(
                currentStep = null,
                isTutorialCompleted = true,
            )
        }
        viewModelScope.launch {
            completeTutorial(TutorialFlow.COLOR_DEMO)
        }
    }

    private fun replayTutorial() {
        _uiState.update {
            it.copy(
                demoState = ColorDemoUiState(),
                currentStep = ColorTutorialStep.TAP_GREEN,
                isTutorialCompleted = false,
            )
        }
        viewModelScope.launch {
            resetTutorials(TutorialFlow.COLOR_DEMO)
        }
    }
}
