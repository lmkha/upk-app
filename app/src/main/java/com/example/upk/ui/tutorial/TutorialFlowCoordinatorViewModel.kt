package com.example.upk.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.analytics.AnalyticsEvent
import com.example.upk.core.analytics.AnalyticsTracker
import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.ui.tutorial.TutorialProgress
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TutorialFlowUiState(
    val activeSegmentIndex: Int = 0,
    val localStepIndex: Int = 0,
    val segmentStepCounts: List<Int> = listOf(1),
    val enterAtLastStep: Boolean = false,
    val isPersisting: Boolean = false,
    val isFlowExited: Boolean = false,
) {
    val totalSteps: Int
        get() = segmentStepCounts.sum()

    val currentGlobalStep: Int
        get() {
            val stepsBeforeActiveSegment = segmentStepCounts
                .take(activeSegmentIndex)
                .sum()
            return (stepsBeforeActiveSegment + localStepIndex + 1).coerceIn(1, totalSteps)
        }

    val progress: TutorialProgress
        get() = TutorialProgress(
            currentStep = currentGlobalStep,
            totalSteps = totalSteps,
        )

    val isFinalSegment: Boolean
        get() = activeSegmentIndex == segmentStepCounts.lastIndex

    val canGoBack: Boolean
        get() = currentGlobalStep > 1
}

sealed interface TutorialFlowIntent {
    data class StepChanged(
        val segmentIndex: Int,
        val localStepIndex: Int,
    ) : TutorialFlowIntent

    data class SegmentCompleted(
        val segmentIndex: Int,
    ) : TutorialFlowIntent

    data class PreviousSegmentRequested(
        val segmentIndex: Int,
    ) : TutorialFlowIntent

    data object FlowSkipped : TutorialFlowIntent
}

/**
 * Graph-scoped coordinator that orchestrates a multi-segment tutorial flow, tracks unified
 * progress and analytics, and awaits persistence completion before signaling flow exit.
 */
@HiltViewModel(assistedFactory = TutorialFlowCoordinatorViewModel.Factory::class)
class TutorialFlowCoordinatorViewModel @AssistedInject constructor(
    @Assisted val flow: TutorialFlow,
    @Assisted segmentStepCounts: List<Int>,
    private val completeTutorialUseCase: CompleteTutorialUseCase,
    private val analyticsTracker: AnalyticsTracker,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            flow: TutorialFlow,
            segmentStepCounts: List<Int>,
        ): TutorialFlowCoordinatorViewModel
    }

    init {
        require(segmentStepCounts.isNotEmpty()) { "segmentStepCounts must not be empty" }
        require(segmentStepCounts.all { it >= 1 }) { "Each segment must have at least 1 step" }
    }

    private val _uiState = MutableStateFlow(
        TutorialFlowUiState(segmentStepCounts = segmentStepCounts.toList()),
    )
    val uiState: StateFlow<TutorialFlowUiState> = _uiState.asStateFlow()

    fun onIntent(intent: TutorialFlowIntent) {
        when (intent) {
            is TutorialFlowIntent.StepChanged -> handleStepChanged(intent)
            is TutorialFlowIntent.SegmentCompleted -> handleSegmentCompleted(intent)
            is TutorialFlowIntent.PreviousSegmentRequested -> handlePreviousSegmentRequested(intent)
            TutorialFlowIntent.FlowSkipped -> handleFlowSkipped()
        }
    }

    private fun handleStepChanged(intent: TutorialFlowIntent.StepChanged) {
        val state = _uiState.value
        if (state.isPersisting || state.isFlowExited || intent.segmentIndex != state.activeSegmentIndex) {
            return
        }
        val maxStepIndex = state.segmentStepCounts[state.activeSegmentIndex] - 1
        val clampedStepIndex = intent.localStepIndex.coerceIn(0, maxStepIndex)
        _uiState.update {
            it.copy(
                localStepIndex = clampedStepIndex,
                enterAtLastStep = false,
            )
        }
    }

    private fun handleSegmentCompleted(intent: TutorialFlowIntent.SegmentCompleted) {
        val state = _uiState.value
        if (state.isPersisting || state.isFlowExited || intent.segmentIndex != state.activeSegmentIndex) {
            return
        }
        if (!state.isFinalSegment) {
            _uiState.update {
                it.copy(
                    activeSegmentIndex = state.activeSegmentIndex + 1,
                    localStepIndex = 0,
                    enterAtLastStep = false,
                )
            }
        } else {
            persistAndExit(
                event = AppAnalyticsEvent.TutorialCompleted(flowKey = flow.key),
            )
        }
    }

    private fun handlePreviousSegmentRequested(intent: TutorialFlowIntent.PreviousSegmentRequested) {
        val state = _uiState.value
        if (
            state.isPersisting ||
            state.isFlowExited ||
            intent.segmentIndex != state.activeSegmentIndex ||
            state.activeSegmentIndex == 0
        ) {
            return
        }
        val previousIndex = state.activeSegmentIndex - 1
        val previousLastStepIndex = state.segmentStepCounts[previousIndex] - 1
        _uiState.update {
            it.copy(
                activeSegmentIndex = previousIndex,
                localStepIndex = previousLastStepIndex,
                enterAtLastStep = true,
            )
        }
    }

    private fun handleFlowSkipped() {
        val state = _uiState.value
        if (state.isPersisting || state.isFlowExited) {
            return
        }
        persistAndExit(
            event = AppAnalyticsEvent.TutorialSkipped(
                flowKey = flow.key,
                stepIndex = state.currentGlobalStep,
            ),
        )
    }

    private fun persistAndExit(event: AnalyticsEvent) {
        if (_uiState.value.isPersisting || _uiState.value.isFlowExited) return
        _uiState.update { it.copy(isPersisting = true) }

        viewModelScope.launch {
            try {
                completeTutorialUseCase(flow)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Keep flow excitable even if persistence fails.
            }
            analyticsTracker.logEvent(event)
            _uiState.update {
                it.copy(
                    isPersisting = false,
                    isFlowExited = true,
                )
            }
        }
    }
}
