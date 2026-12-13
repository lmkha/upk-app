package com.example.upk.ui.tutorial

import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowPhase
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.tutorial.domain.repository.TutorialFlowSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Test

private class FakeTutorialFlowSessionManager : TutorialFlowSessionManager {

    private var nextSessionId = 0L
    private val _state = MutableStateFlow(TutorialFlowState())
    override val state: StateFlow<TutorialFlowState> = _state.asStateFlow()

    val startedCalls = mutableListOf<Pair<TutorialFlow, List<TutorialSegmentDescriptor>>>()
    val clearedSessionIds = mutableListOf<Long>()

    override fun start(
        flow: TutorialFlow,
        segments: List<TutorialSegmentDescriptor>,
    ): Long {
        startedCalls += flow to segments
        nextSessionId += 1L
        val newId = nextSessionId
        _state.value = TutorialFlowState(
            sessionId = newId,
            phase = TutorialFlowPhase.Active(
                com.example.upk.tutorial.domain.models.TutorialCursor(0, 0),
            ),
            segmentIds = segments.map { it.id },
            segmentStepCounts = segments.map { it.stepCount },
            enabledSegmentIndices = segments.indices.toList(),
        )
        return newId
    }

    override fun clear(sessionId: Long) {
        clearedSessionIds += sessionId
        if (_state.value.sessionId == sessionId) {
            _state.value = TutorialFlowState()
        }
    }

    override fun observeSegment(segmentId: TutorialSegmentId): Flow<TutorialSegmentSnapshot> =
        state.map { it.snapshotFor(segmentId) }

    override fun next(segmentId: TutorialSegmentId) = Unit

    override fun previous(segmentId: TutorialSegmentId) = Unit

    override fun skip(segmentId: TutorialSegmentId) = Unit

    override fun onExitAnimationFinished(segmentId: TutorialSegmentId) = Unit

    override fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    ) = Unit

    override fun clearSession(key: TutorialSessionKey<*>) = Unit
}

class TutorialFlowHostViewModelTest {

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)
    private val testSegments = listOf(
        TutorialSegmentDescriptor(id = TutorialSegmentId("seg_0"), stepCount = 3),
        TutorialSegmentDescriptor(id = TutorialSegmentId("seg_1"), stepCount = 1),
    )

    @Test
    fun `init starts session with flow and segments and onCleared clears owned sessionId`() {
        val manager = FakeTutorialFlowSessionManager()

        val viewModel = TutorialFlowHostViewModel(
            flow = testFlow,
            segments = testSegments,
            sessionManager = manager,
        )

        assertEquals(1L, viewModel.sessionId)
        assertEquals(listOf(testFlow to testSegments), manager.startedCalls)
        assertEquals(1L, viewModel.state.value.sessionId)

        viewModel.onCleared()

        assertEquals(listOf(1L), manager.clearedSessionIds)
        assertEquals(TutorialFlowPhase.Idle, viewModel.state.value.phase)
    }

    @Test
    fun `onCleared passes only its own sessionId when a newer session replaced it`() {
        val manager = FakeTutorialFlowSessionManager()
        val firstViewModel = TutorialFlowHostViewModel(
            flow = testFlow,
            segments = testSegments,
            sessionManager = manager,
        )
        val secondViewModel = TutorialFlowHostViewModel(
            flow = testFlow,
            segments = testSegments,
            sessionManager = manager,
        )

        firstViewModel.onCleared()

        assertEquals(listOf(1L), manager.clearedSessionIds)
        assertEquals(2L, secondViewModel.state.value.sessionId)
        assertEquals(TutorialFlowPhase.Active(com.example.upk.tutorial.domain.models.TutorialCursor(0, 0)), secondViewModel.state.value.phase)
    }
}
