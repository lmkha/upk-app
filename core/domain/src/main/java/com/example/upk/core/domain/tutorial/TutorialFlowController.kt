package com.example.upk.core.domain.tutorial

import kotlinx.coroutines.flow.Flow

/**
 * Projected tutorial flow state visible to an individual segment identified by [TutorialSegmentId].
 */
sealed interface TutorialSegmentSnapshot {
    /** This segment is not currently running (flow idle, another segment active, or flow finished). */
    data object Inactive : TutorialSegmentSnapshot

    /** This segment is actively displaying the step at [stepIndex]. */
    data class Active(
        val stepIndex: Int,
        val currentGlobalStep: Int = 1,
        val totalSteps: Int = 1,
        val canGoBack: Boolean = false,
        val isFinalStep: Boolean = false,
        val session: TutorialSessionSnapshot = TutorialSessionSnapshot.Empty,
    ) : TutorialSegmentSnapshot

    /** This segment is playing its reverse exit animation before segment handoff or flow exit. */
    data object Exiting : TutorialSegmentSnapshot
}

/**
 * Consumer contract exposed to feature tutorial ViewModels to observe the active segment slice and
 * dispatch step progression, exit completion, or shared session updates.
 */
interface TutorialFlowController {
    fun observeSegment(segmentId: TutorialSegmentId): Flow<TutorialSegmentSnapshot>

    fun next(segmentId: TutorialSegmentId)

    fun previous(segmentId: TutorialSegmentId)

    fun skip(segmentId: TutorialSegmentId)

    fun onExitAnimationFinished(segmentId: TutorialSegmentId)

    fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    )

    fun clearSession(key: TutorialSessionKey<*>)
}
