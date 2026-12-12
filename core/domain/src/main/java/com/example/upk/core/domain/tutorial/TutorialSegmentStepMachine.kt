package com.example.upk.core.domain.tutorial

/**
 * Snapshot state managed by [TutorialSegmentStepMachine] for a feature tutorial segment.
 */
data class TutorialSegmentState<Step : TutorialSegmentStep, SampleState>(
    val sampleState: SampleState,
    val currentStep: Step?,
    val currentStepIndex: Int?,
    val canGoBackToPreviousSegment: Boolean,
    val exit: TutorialSegmentExit? = null,
) {
    val canGoBack: Boolean
        get() = currentStep != null &&
            exit == null &&
            ((currentStepIndex ?: 0) > 0 || canGoBackToPreviousSegment)
}

/**
 * Deterministic step state machine for a feature tutorial segment. Every step transition computes
 * the sandbox [SampleState] from [stateForStep] so forward, backward, and `startAtLastStep` entries
 * never drift out of sync.
 */
class TutorialSegmentStepMachine<Step : TutorialSegmentStep, SampleState>(
    private val steps: List<Step>,
    private val canGoBackToPreviousSegment: Boolean = false,
    private val stateForStep: (Step) -> SampleState,
) {
    init {
        require(steps.isNotEmpty()) { "steps must not be empty" }
    }

    fun initialState(startAtLastStep: Boolean = false): TutorialSegmentState<Step, SampleState> {
        val index = if (startAtLastStep) steps.lastIndex else 0
        val step = steps[index]
        return TutorialSegmentState(
            sampleState = stateForStep(step),
            currentStep = step,
            currentStepIndex = index,
            canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        )
    }

    fun advance(
        state: TutorialSegmentState<Step, SampleState>,
    ): TutorialSegmentState<Step, SampleState> {
        if (state.exit != null) return state
        val currentIndex = state.currentStepIndex ?: return state
        val nextIndex = currentIndex + 1
        if (nextIndex > steps.lastIndex) {
            return exit(state, TutorialSegmentExit.COMPLETED)
        }
        val nextStep = steps[nextIndex]
        return state.copy(
            sampleState = stateForStep(nextStep),
            currentStep = nextStep,
            currentStepIndex = nextIndex,
        )
    }

    fun previous(
        state: TutorialSegmentState<Step, SampleState>,
    ): TutorialSegmentState<Step, SampleState> {
        if (state.exit != null) return state
        val currentIndex = state.currentStepIndex ?: return state
        return if (currentIndex > 0) {
            val previousIndex = currentIndex - 1
            val previousStep = steps[previousIndex]
            state.copy(
                sampleState = stateForStep(previousStep),
                currentStep = previousStep,
                currentStepIndex = previousIndex,
            )
        } else if (state.canGoBackToPreviousSegment) {
            exit(state, TutorialSegmentExit.PREVIOUS)
        } else {
            state
        }
    }

    fun skip(
        state: TutorialSegmentState<Step, SampleState>,
    ): TutorialSegmentState<Step, SampleState> = exit(state, TutorialSegmentExit.SKIPPED)

    fun updateSampleState(
        state: TutorialSegmentState<Step, SampleState>,
        transform: (SampleState) -> SampleState,
    ): TutorialSegmentState<Step, SampleState> {
        if (state.exit != null || state.currentStep == null) return state
        return state.copy(sampleState = transform(state.sampleState))
    }

    private fun exit(
        state: TutorialSegmentState<Step, SampleState>,
        exit: TutorialSegmentExit,
    ): TutorialSegmentState<Step, SampleState> {
        if (state.exit != null) return state
        return state.copy(
            currentStep = null,
            currentStepIndex = null,
            exit = exit,
        )
    }
}
