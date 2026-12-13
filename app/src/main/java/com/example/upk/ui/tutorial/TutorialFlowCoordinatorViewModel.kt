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

/**
 * Current position inside a tutorial flow expressed by zero-based segment and local step indices.
 */
data class TutorialCursor(
    val segmentIndex: Int,
    val stepIndex: Int,
) {
    init {
        require(segmentIndex >= 0) { "segmentIndex must be non-negative" }
        require(stepIndex >= 0) { "stepIndex must be non-negative" }
    }
}

/**
 * Action scheduled by [TutorialFlowCoordinatorViewModel] once the outgoing segment finishes its
 * exit reveal animation.
 */
sealed interface TutorialPendingTransition {
    data class MoveTo(val target: TutorialCursor) : TutorialPendingTransition

    data object CompleteFlow : TutorialPendingTransition

    data class SkipFlow(val globalStepAtSkip: Int) : TutorialPendingTransition
}

/**
 * Lifecycle phase of a multi-segment tutorial flow owned by [TutorialFlowCoordinatorViewModel].
 */
sealed interface TutorialFlowPhase {
    data class Active(val cursor: TutorialCursor) : TutorialFlowPhase

    data class Exiting(
        val fromSegmentIndex: Int,
        val fromStepIndex: Int,
        val pending: TutorialPendingTransition,
    ) : TutorialFlowPhase

    data object Persisting : TutorialFlowPhase

    data object Exited : TutorialFlowPhase
}

data class TutorialFlowUiState(
    val phase: TutorialFlowPhase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
    val segmentStepCounts: List<Int> = listOf(1),
    val enabledSegmentIndices: List<Int> = segmentStepCounts.indices.toList(),
    val session: TutorialSessionSnapshot = TutorialSessionSnapshot.Empty,
    val isSegmentTransition: Boolean = false,
) {
    val activeCursor: TutorialCursor?
        get() = (phase as? TutorialFlowPhase.Active)?.cursor

    val totalSteps: Int
        get() = enabledSegmentIndices.sumOf { segmentStepCounts[it] }.coerceAtLeast(1)

    val currentGlobalStep: Int
        get() = when (val currentPhase = phase) {
            is TutorialFlowPhase.Active -> globalStepFor(
                segmentIndex = currentPhase.cursor.segmentIndex,
                stepIndex = currentPhase.cursor.stepIndex,
            )
            is TutorialFlowPhase.Exiting -> globalStepFor(
                segmentIndex = currentPhase.fromSegmentIndex,
                stepIndex = currentPhase.fromStepIndex,
            )
            TutorialFlowPhase.Persisting,
            TutorialFlowPhase.Exited,
            -> totalSteps
        }

    val progress: TutorialProgress
        get() = TutorialProgress(
            currentStep = currentGlobalStep,
            totalSteps = totalSteps,
        )

    val canGoBack: Boolean
        get() {
            val cursor = activeCursor ?: return false
            return cursor.stepIndex > 0 || hasPreviousEnabledSegment(cursor.segmentIndex)
        }

    val isFinalStep: Boolean
        get() {
            val cursor = activeCursor ?: return false
            return isLastEnabledSegment(cursor.segmentIndex) &&
                cursor.stepIndex == segmentStepCounts[cursor.segmentIndex] - 1
        }

    fun activeStepIndexFor(segmentIndex: Int): Int? {
        val cursor = activeCursor ?: return null
        return if (cursor.segmentIndex == segmentIndex) cursor.stepIndex else null
    }

    fun isLastEnabledSegment(segmentIndex: Int): Boolean =
        enabledSegmentIndices.none { it > segmentIndex }

    fun hasPreviousEnabledSegment(segmentIndex: Int): Boolean =
        enabledSegmentIndices.any { it < segmentIndex }

    private fun globalStepFor(
        segmentIndex: Int,
        stepIndex: Int,
    ): Int {
        val stepsBeforeSegment = enabledSegmentIndices
            .filter { it < segmentIndex }
            .sumOf { segmentStepCounts[it] }
        return (stepsBeforeSegment + stepIndex + 1).coerceIn(1, totalSteps)
    }
}

sealed interface TutorialFlowIntent {
    data class NextRequested(
        val segmentIndex: Int,
    ) : TutorialFlowIntent

    data class PreviousRequested(
        val segmentIndex: Int,
    ) : TutorialFlowIntent

    data class SkipRequested(
        val segmentIndex: Int,
    ) : TutorialFlowIntent

    data class ExitAnimationFinished(
        val segmentIndex: Int,
    ) : TutorialFlowIntent

    data class UpdateSessionValue<T : Any>(
        val key: TutorialSessionKey<T>,
        val value: T,
    ) : TutorialFlowIntent

    data class ClearSessionValue(
        val key: TutorialSessionKey<*>,
    ) : TutorialFlowIntent
}

/**
 * Graph-scoped single-source-of-truth coordinator that owns the tutorial cursor, exit animation
 * handoff phase, shared sandbox session state, conditional segments, unified progress, analytics,
 * and persistence before flow exit.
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
        require(segments.all { it.stepCount >= 1 }) { "Each segment must have at least 1 step" }
        initialEnabledSegmentIndices = computeEnabledSegmentIndices(TutorialSessionSnapshot.Empty)
        require(initialEnabledSegmentIndices.isNotEmpty()) {
            "At least one tutorial segment must be enabled"
        }
    }

    private val _uiState = MutableStateFlow(
        TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(
                TutorialCursor(
                    segmentIndex = initialEnabledSegmentIndices.first(),
                    stepIndex = 0,
                ),
            ),
            segmentStepCounts = segments.map { it.stepCount },
            enabledSegmentIndices = initialEnabledSegmentIndices,
            session = TutorialSessionSnapshot.Empty,
        ),
    )
    val uiState: StateFlow<TutorialFlowUiState> = _uiState.asStateFlow()

    fun onIntent(intent: TutorialFlowIntent) {
        when (intent) {
            is TutorialFlowIntent.NextRequested -> handleNextRequested(intent)
            is TutorialFlowIntent.PreviousRequested -> handlePreviousRequested(intent)
            is TutorialFlowIntent.SkipRequested -> handleSkipRequested(intent)
            is TutorialFlowIntent.ExitAnimationFinished -> handleExitAnimationFinished(intent)
            is TutorialFlowIntent.UpdateSessionValue<*> -> handleUpdateSessionValue(intent)
            is TutorialFlowIntent.ClearSessionValue -> handleClearSessionValue(intent)
        }
    }

    private fun handleNextRequested(intent: TutorialFlowIntent.NextRequested) {
        val state = _uiState.value
        val activePhase = state.phase as? TutorialFlowPhase.Active ?: return
        val cursor = activePhase.cursor
        if (intent.segmentIndex != cursor.segmentIndex) return

        val lastStepIndex = state.segmentStepCounts[cursor.segmentIndex] - 1
        if (cursor.stepIndex < lastStepIndex) {
            _uiState.update {
                it.copy(
                    phase = TutorialFlowPhase.Active(
                        cursor.copy(stepIndex = cursor.stepIndex + 1),
                    ),
                )
            }
            return
        }

        val nextEnabledIndex = state.enabledSegmentIndices.firstOrNull { it > cursor.segmentIndex }
        val pending = if (nextEnabledIndex != null) {
            TutorialPendingTransition.MoveTo(
                target = TutorialCursor(segmentIndex = nextEnabledIndex, stepIndex = 0),
            )
        } else {
            TutorialPendingTransition.CompleteFlow
        }
        _uiState.update {
            it.copy(
                phase = TutorialFlowPhase.Exiting(
                    fromSegmentIndex = cursor.segmentIndex,
                    fromStepIndex = cursor.stepIndex,
                    pending = pending,
                ),
            )
        }
    }

    private fun handlePreviousRequested(intent: TutorialFlowIntent.PreviousRequested) {
        val state = _uiState.value
        val activePhase = state.phase as? TutorialFlowPhase.Active ?: return
        val cursor = activePhase.cursor
        if (intent.segmentIndex != cursor.segmentIndex) return

        if (cursor.stepIndex > 0) {
            _uiState.update {
                it.copy(
                    phase = TutorialFlowPhase.Active(
                        cursor.copy(stepIndex = cursor.stepIndex - 1),
                    ),
                )
            }
            return
        }

        val previousEnabledIndex = state.enabledSegmentIndices.lastOrNull {
            it < cursor.segmentIndex
        } ?: return
        val previousLastStepIndex = state.segmentStepCounts[previousEnabledIndex] - 1
        _uiState.update {
            it.copy(
                phase = TutorialFlowPhase.Exiting(
                    fromSegmentIndex = cursor.segmentIndex,
                    fromStepIndex = cursor.stepIndex,
                    pending = TutorialPendingTransition.MoveTo(
                        target = TutorialCursor(
                            segmentIndex = previousEnabledIndex,
                            stepIndex = previousLastStepIndex,
                        ),
                    ),
                ),
            )
        }
    }

    private fun handleSkipRequested(intent: TutorialFlowIntent.SkipRequested) {
        val state = _uiState.value
        val activePhase = state.phase as? TutorialFlowPhase.Active ?: return
        val cursor = activePhase.cursor
        if (intent.segmentIndex != cursor.segmentIndex) return

        _uiState.update {
            it.copy(
                phase = TutorialFlowPhase.Exiting(
                    fromSegmentIndex = cursor.segmentIndex,
                    fromStepIndex = cursor.stepIndex,
                    pending = TutorialPendingTransition.SkipFlow(
                        globalStepAtSkip = state.currentGlobalStep,
                    ),
                ),
            )
        }
    }

    private fun handleExitAnimationFinished(intent: TutorialFlowIntent.ExitAnimationFinished) {
        val exitingPhase = _uiState.value.phase as? TutorialFlowPhase.Exiting ?: return
        if (intent.segmentIndex != exitingPhase.fromSegmentIndex) return

        when (val pending = exitingPhase.pending) {
            is TutorialPendingTransition.MoveTo -> {
                _uiState.update {
                    it.copy(
                        phase = TutorialFlowPhase.Active(pending.target),
                        isSegmentTransition = true,
                    )
                }
            }
            TutorialPendingTransition.CompleteFlow -> {
                persistAndExit(
                    event = AppAnalyticsEvent.TutorialCompleted(flowKey = flow.key),
                )
            }
            is TutorialPendingTransition.SkipFlow -> {
                persistAndExit(
                    event = AppAnalyticsEvent.TutorialSkipped(
                        flowKey = flow.key,
                        stepIndex = pending.globalStepAtSkip,
                    ),
                )
            }
        }
    }

    private fun <T : Any> handleUpdateSessionValue(intent: TutorialFlowIntent.UpdateSessionValue<T>) {
        val activePhase = _uiState.value.phase as? TutorialFlowPhase.Active ?: return
        val updatedSession = _uiState.value.session.withValue(intent.key, intent.value)
        val updatedEnabled = computeEnabledSegmentIndices(
            session = updatedSession,
            fallbackIndex = activePhase.cursor.segmentIndex,
        )
        _uiState.update {
            it.copy(
                session = updatedSession,
                enabledSegmentIndices = updatedEnabled,
            )
        }
    }

    private fun handleClearSessionValue(intent: TutorialFlowIntent.ClearSessionValue) {
        val activePhase = _uiState.value.phase as? TutorialFlowPhase.Active ?: return
        val updatedSession = _uiState.value.session.withoutValue(intent.key)
        val updatedEnabled = computeEnabledSegmentIndices(
            session = updatedSession,
            fallbackIndex = activePhase.cursor.segmentIndex,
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

    private fun persistAndExit(event: AnalyticsEvent) {
        val currentPhase = _uiState.value.phase
        if (currentPhase == TutorialFlowPhase.Persisting || currentPhase == TutorialFlowPhase.Exited) {
            return
        }
        _uiState.update { it.copy(phase = TutorialFlowPhase.Persisting) }

        viewModelScope.launch {
            try {
                completeTutorialUseCase(flow)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Keep flow exitable even if persistence fails.
            }
            analyticsTracker.logEvent(event)
            _uiState.update { it.copy(phase = TutorialFlowPhase.Exited) }
        }
    }
}
