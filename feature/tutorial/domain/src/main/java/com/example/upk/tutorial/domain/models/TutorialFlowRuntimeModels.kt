package com.example.upk.tutorial.domain.models

import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot

/**
 * Predicate deciding whether a tutorial segment participates in the flow for the given session.
 */
fun interface TutorialSegmentCondition {
    fun isEnabled(session: TutorialSessionSnapshot): Boolean
}

val AlwaysEnabledTutorialSegmentCondition: TutorialSegmentCondition =
    TutorialSegmentCondition { true }

/**
 * Identity, step count, and enablement condition for a segment orchestrated in a tutorial flow.
 */
data class TutorialSegmentDescriptor(
    val id: TutorialSegmentId,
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
 * Action scheduled once the outgoing segment finishes its exit reveal animation.
 */
sealed interface TutorialPendingTransition {
    data class MoveTo(val target: TutorialCursor) : TutorialPendingTransition

    data object CompleteFlow : TutorialPendingTransition

    data class SkipFlow(val globalStepAtSkip: Int) : TutorialPendingTransition
}

/**
 * Lifecycle phase of the active tutorial flow session.
 */
sealed interface TutorialFlowPhase {
    data object Idle : TutorialFlowPhase

    data class Active(val cursor: TutorialCursor) : TutorialFlowPhase

    data class Exiting(
        val fromSegmentIndex: Int,
        val fromStepIndex: Int,
        val pending: TutorialPendingTransition,
    ) : TutorialFlowPhase

    data object Persisting : TutorialFlowPhase

    data object Exited : TutorialFlowPhase
}

/**
 * Complete runtime state of the currently running tutorial flow session.
 */
data class TutorialFlowState(
    val sessionId: Long = 0L,
    val phase: TutorialFlowPhase = TutorialFlowPhase.Idle,
    val segmentIds: List<TutorialSegmentId> = emptyList(),
    val segmentStepCounts: List<Int> = emptyList(),
    val enabledSegmentIndices: List<Int> = emptyList(),
    val session: TutorialSessionSnapshot = TutorialSessionSnapshot.Empty,
    val isSegmentTransition: Boolean = false,
) {
    val activeCursor: TutorialCursor?
        get() = (phase as? TutorialFlowPhase.Active)?.cursor

    val totalSteps: Int
        get() = enabledSegmentIndices.sumOf { segmentStepCounts[it] }.coerceAtLeast(1)

    val currentGlobalStep: Int
        get() = when (val currentPhase = phase) {
            TutorialFlowPhase.Idle -> 1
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

    fun snapshotFor(segmentId: TutorialSegmentId): TutorialSegmentSnapshot {
        val segmentIndex = segmentIds.indexOf(segmentId)
        if (segmentIndex < 0) {
            return TutorialSegmentSnapshot.Inactive
        }
        return when (val currentPhase = phase) {
            is TutorialFlowPhase.Active -> {
                if (currentPhase.cursor.segmentIndex == segmentIndex) {
                    TutorialSegmentSnapshot.Active(
                        stepIndex = currentPhase.cursor.stepIndex,
                        currentGlobalStep = currentGlobalStep,
                        totalSteps = totalSteps,
                        canGoBack = canGoBack,
                        isFinalStep = isFinalStep,
                        session = session,
                    )
                } else {
                    TutorialSegmentSnapshot.Inactive
                }
            }
            is TutorialFlowPhase.Exiting -> {
                if (currentPhase.fromSegmentIndex == segmentIndex) {
                    TutorialSegmentSnapshot.Exiting
                } else {
                    TutorialSegmentSnapshot.Inactive
                }
            }
            TutorialFlowPhase.Idle,
            TutorialFlowPhase.Persisting,
            TutorialFlowPhase.Exited,
            -> TutorialSegmentSnapshot.Inactive
        }
    }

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
