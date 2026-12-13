package com.example.upk.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.analytics.AnalyticsEvent
import com.example.upk.core.analytics.AnalyticsTracker
import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.model.TutorialProgress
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

/**
 * Predicate deciding whether a tutorial segment participates in the flow for the given session.
 */
fun interface TutorialSegmentCondition {
    fun isEnabled(session: TutorialSessionSnapshot): Boolean
}

internal val AlwaysEnabledTutorialSegmentCondition: TutorialSegmentCondition =
    TutorialSegmentCondition { true }

/**
 * Step count and enablement condition for a segment orchestrated by [TutorialFlowCoordinatorViewModel].
 */
data class TutorialSegmentDescriptor(
    val stepCount: Int,
    val isEnabled: TutorialSegmentCondition = AlwaysEnabledTutorialSegmentCondition,
) {
    init {
        require(stepCount >= 1) { "Each segment must have at least 1 step" }
    }
}

data class TutorialFlowUiState(
    val activeSegmentIndex: Int = 0,
    val localStepIndex: Int = 0,
    val segmentStepCounts: List<Int> = listOf(1),
    val enabledSegmentIndices: List<Int> = segmentStepCounts.indices.toList(),
    val session: TutorialSessionSnapshot = TutorialSessionSnapshot.Empty,
    val enterAtLastStep: Boolean = false,
    val isSegmentTransition: Boolean = false,
    val isPersisting: Boolean = false,
    val isFlowExited: Boolean = false,
) {
    val totalSteps: Int
        get() = enabledSegmentIndices.sumOf { segmentStepCounts[it] }.coerceAtLeast(1)

    val currentGlobalStep: Int
        get() {
            val stepsBeforeActiveSegment = enabledSegmentIndices
                .filter { it < activeSegmentIndex }
                .sumOf { segmentStepCounts[it] }
            return (stepsBeforeActiveSegment + localStepIndex + 1).coerceIn(1, totalSteps)
        }

    val progress: TutorialProgress
        get() = TutorialProgress(
            currentStep = currentGlobalStep,
            totalSteps = totalSteps,
        )

    val isFinalSegment: Boolean
        get() = isLastEnabledSegment(activeSegmentIndex)

    val canGoBack: Boolean
        get() = currentGlobalStep > 1

    fun isLastEnabledSegment(segmentIndex: Int): Boolean =
        enabledSegmentIndices.none { it > segmentIndex }

    fun hasPreviousEnabledSegment(segmentIndex: Int): Boolean =
        enabledSegmentIndices.any { it < segmentIndex }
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

    data class UpdateSessionValue<T : Any>(
        val key: TutorialSessionKey<T>,
        val value: T,
    ) : TutorialFlowIntent

    data class ClearSessionValue(
        val key: TutorialSessionKey<*>,
    ) : TutorialFlowIntent

    data object FlowSkipped : TutorialFlowIntent
}

/**
 * Graph-scoped coordinator that orchestrates a multi-segment tutorial flow, manages shared
 * sandbox session state and conditional segments, tracks unified progress and analytics, and
 * awaits persistence completion before signaling flow exit.
 */
@HiltViewModel(assistedFactory = TutorialFlowCoordinatorViewModel.Factory::class)
class TutorialFlowCoordinatorViewModel @AssistedInject constructor(
    @Assisted val flow: TutorialFlow,
    @Assisted segments: List<TutorialSegmentDescriptor>,
    private val completeTutorialUseCase: CompleteTutorialUseCase,
    private val analyticsTracker: AnalyticsTracker,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            flow: TutorialFlow,
            segments: List<TutorialSegmentDescriptor>,
        ): TutorialFlowCoordinatorViewModel
    }

    private val segmentConditions: List<TutorialSegmentCondition> = segments.map { it.isEnabled }
    private val initialEnabledSegmentIndices: List<Int>

    init {
        require(segments.isNotEmpty()) { "segments must not be empty" }
        initialEnabledSegmentIndices = computeEnabledSegmentIndices(TutorialSessionSnapshot.Empty)
        require(initialEnabledSegmentIndices.isNotEmpty()) {
            "At least one tutorial segment must be enabled"
        }
    }

    private val _uiState = MutableStateFlow(
        TutorialFlowUiState(
            activeSegmentIndex = initialEnabledSegmentIndices.first(),
            segmentStepCounts = segments.map { it.stepCount },
            enabledSegmentIndices = initialEnabledSegmentIndices,
            session = TutorialSessionSnapshot.Empty,
        ),
    )
    val uiState: StateFlow<TutorialFlowUiState> = _uiState.asStateFlow()

    fun onIntent(intent: TutorialFlowIntent) {
        when (intent) {
            is TutorialFlowIntent.StepChanged -> handleStepChanged(intent)
            is TutorialFlowIntent.SegmentCompleted -> handleSegmentCompleted(intent)
            is TutorialFlowIntent.PreviousSegmentRequested -> handlePreviousSegmentRequested(intent)
            is TutorialFlowIntent.UpdateSessionValue<*> -> handleUpdateSessionValue(intent)
            is TutorialFlowIntent.ClearSessionValue -> handleClearSessionValue(intent)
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
        val nextEnabledIndex = state.enabledSegmentIndices.firstOrNull { it > state.activeSegmentIndex }
        if (nextEnabledIndex != null) {
            _uiState.update {
                it.copy(
                    activeSegmentIndex = nextEnabledIndex,
                    localStepIndex = 0,
                    enterAtLastStep = false,
                    isSegmentTransition = true,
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
        if (state.isPersisting || state.isFlowExited || intent.segmentIndex != state.activeSegmentIndex) {
            return
        }
        val previousEnabledIndex = state.enabledSegmentIndices.lastOrNull {
            it < state.activeSegmentIndex
        } ?: return
        val previousLastStepIndex = state.segmentStepCounts[previousEnabledIndex] - 1
        _uiState.update {
            it.copy(
                activeSegmentIndex = previousEnabledIndex,
                localStepIndex = previousLastStepIndex,
                enterAtLastStep = true,
                isSegmentTransition = true,
            )
        }
    }

    private fun <T : Any> handleUpdateSessionValue(intent: TutorialFlowIntent.UpdateSessionValue<T>) {
        val state = _uiState.value
        if (state.isPersisting || state.isFlowExited) {
            return
        }
        val updatedSession = state.session.withValue(intent.key, intent.value)
        val updatedEnabled = computeEnabledSegmentIndices(
            session = updatedSession,
            fallbackIndex = state.activeSegmentIndex,
        )
        _uiState.update {
            it.copy(
                session = updatedSession,
                enabledSegmentIndices = updatedEnabled,
            )
        }
    }

    private fun handleClearSessionValue(intent: TutorialFlowIntent.ClearSessionValue) {
        val state = _uiState.value
        if (state.isPersisting || state.isFlowExited) {
            return
        }
        val updatedSession = state.session.withoutValue(intent.key)
        val updatedEnabled = computeEnabledSegmentIndices(
            session = updatedSession,
            fallbackIndex = state.activeSegmentIndex,
        )
        _uiState.update {
            it.copy(
                session = updatedSession,
                enabledSegmentIndices = updatedEnabled,
            )
        }
    }

    private fun computeEnabledSegmentIndices(
        session: TutorialSessionSnapshot,
        fallbackIndex: Int? = null,
    ): List<Int> {
        val enabled = segmentConditions.indices.filter { segmentConditions[it].isEnabled(session) }
        if (enabled.isNotEmpty()) {
            return enabled
        }
        return if (fallbackIndex != null && fallbackIndex in segmentConditions.indices) {
            listOf(fallbackIndex)
        } else {
            emptyList()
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
