package com.example.upk.tutorial.domain.repository

import com.example.upk.core.domain.tutorial.TutorialFlowController
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import kotlinx.coroutines.flow.StateFlow

/**
 * Orchestration contract pairing lifecycle management (`start`/`clear` and full [TutorialFlowState])
 * with the consumer [TutorialFlowController] API used by segment ViewModels.
 */
interface TutorialFlowSessionManager : TutorialFlowController {
    val state: StateFlow<TutorialFlowState>

    fun start(
        flow: TutorialFlow,
        segments: List<TutorialSegmentDescriptor>,
    ): Long

    fun clear(sessionId: Long)
}
