package com.example.upk.ui.tutorial

import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.tutorial.domain.models.AlwaysEnabledTutorialSegmentCondition
import com.example.upk.tutorial.domain.models.TutorialCursor
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowPhase
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialPendingTransition
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialSegmentNavigationTest {

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)
    private val segment0 = TutorialSegmentId("seg_0")
    private val segment1 = TutorialSegmentId("seg_1")
    private val segment2 = TutorialSegmentId("seg_2")

    // ---------- TutorialFlowGraphConfig validation ----------

    @Test
    fun `config accepts matching non-empty segment routes and descriptors`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val descriptors = listOf(
            TutorialSegmentDescriptor(id = segment0, stepCount = 4),
            TutorialSegmentDescriptor(id = segment1, stepCount = 1),
        )

        val config = TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = routes,
            segmentDescriptors = descriptors,
        )

        assertEquals(testFlow, config.flow)
        assertEquals(Destination.SettingsGraph.AppearanceTutorialGraph, config.graphRoute)
        assertEquals(routes, config.segmentRoutes)
        assertEquals(descriptors, config.segmentDescriptors)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty segmentRoutes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = emptyList(),
            segmentDescriptors = emptyList(),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mismatched segmentRoutes and segmentDescriptors sizes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentDescriptors = listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 4),
            ),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate segment routes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            ),
            segmentDescriptors = listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 4),
                TutorialSegmentDescriptor(id = segment1, stepCount = 1),
            ),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate segment ids throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentDescriptors = listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 4),
                TutorialSegmentDescriptor(id = segment0, stepCount = 1),
            ),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mismatched segmentRoutes and segmentOverlayConfigs sizes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentDescriptors = listOf(
                TutorialSegmentDescriptor(
                    id = segment0,
                    stepCount = 4,
                    isEnabled = AlwaysEnabledTutorialSegmentCondition,
                ),
                TutorialSegmentDescriptor(id = segment1, stepCount = 1),
            ),
            segmentOverlayConfigs = emptyList(),
        )
    }

    // ---------- Segment navigation resolution ----------

    @Test
    fun `returns None when Active cursor matches current segment`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
            sessionId = 1L,
            segmentIndex = 0,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.None, action)
    }

    @Test
    fun `returns NavigateToSegment with next route when advancing forward`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 1, stepIndex = 0)),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
            sessionId = 1L,
            segmentIndex = 0,
            segmentRoutes = routes,
        )

        assertEquals(
            TutorialSegmentNavigationAction.NavigateToSegment(
                targetRoute = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            action,
        )
    }

    @Test
    fun `returns NavigateToSegment with previous route when navigating backward`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 3)),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
            sessionId = 1L,
            segmentIndex = 1,
            segmentRoutes = routes,
        )

        assertEquals(
            TutorialSegmentNavigationAction.NavigateToSegment(
                targetRoute = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            ),
            action,
        )
    }

    @Test
    fun `resolves forward and backward targets across a three-segment flow`() {
        val routes = listOf("seg_0", "seg_1", "seg_2")
        val forwardState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 2, stepIndex = 0)),
            segmentIds = listOf(segment0, segment1, segment2),
            segmentStepCounts = listOf(2, 3, 1),
            enabledSegmentIndices = listOf(0, 1, 2),
        )
        val backwardState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 1)),
            segmentIds = listOf(segment0, segment1, segment2),
            segmentStepCounts = listOf(2, 3, 1),
            enabledSegmentIndices = listOf(0, 1, 2),
        )

        val forwardAction = resolveTutorialSegmentNavigation(
            state = forwardState,
            sessionId = 1L,
            segmentIndex = 1,
            segmentRoutes = routes,
        )
        val backwardAction = resolveTutorialSegmentNavigation(
            state = backwardState,
            sessionId = 1L,
            segmentIndex = 1,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.NavigateToSegment("seg_2"), forwardAction)
        assertEquals(TutorialSegmentNavigationAction.NavigateToSegment("seg_0"), backwardAction)
    }

    @Test
    fun `returns None during Idle, Exiting, and Persisting phases`() {
        val routes = listOf("seg_0", "seg_1")
        val idleState = TutorialFlowState(sessionId = 1L, phase = TutorialFlowPhase.Idle)
        val exitingMoveState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Exiting(
                fromSegmentIndex = 0,
                fromStepIndex = 3,
                pending = TutorialPendingTransition.MoveTo(
                    target = TutorialCursor(segmentIndex = 1, stepIndex = 0),
                ),
            ),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )
        val exitingCompleteState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Exiting(
                fromSegmentIndex = 1,
                fromStepIndex = 0,
                pending = TutorialPendingTransition.CompleteFlow,
            ),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )
        val persistingState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Persisting,
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )

        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(idleState, sessionId = 1L, segmentIndex = 0, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(exitingMoveState, sessionId = 1L, segmentIndex = 0, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(exitingCompleteState, sessionId = 1L, segmentIndex = 1, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(persistingState, sessionId = 1L, segmentIndex = 1, segmentRoutes = routes),
        )
    }

    @Test
    fun `returns ExitFlow when phase is Exited for matching sessionId`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowState(
            sessionId = 3L,
            phase = TutorialFlowPhase.Exited,
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )

        assertEquals(
            TutorialSegmentNavigationAction.ExitFlow,
            resolveTutorialSegmentNavigation(state = state, sessionId = 3L, segmentIndex = 0, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.ExitFlow,
            resolveTutorialSegmentNavigation(state = state, sessionId = 3L, segmentIndex = 1, segmentRoutes = routes),
        )
    }

    @Test
    fun `returns None when state sessionId does not match host sessionId`() {
        val routes = listOf("seg_0", "seg_1")
        val exitedState = TutorialFlowState(
            sessionId = 2L,
            phase = TutorialFlowPhase.Exited,
        )
        val navigateState = TutorialFlowState(
            sessionId = 2L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 1, stepIndex = 0)),
        )

        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(exitedState, sessionId = 1L, segmentIndex = 0, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(navigateState, sessionId = 1L, segmentIndex = 0, segmentRoutes = routes),
        )
    }

    @Test
    fun `resolves navigation skipping disabled middle segment forward and backward`() {
        val routes = listOf("seg_0", "seg_1", "seg_2")
        val forwardState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 2, stepIndex = 0)),
            segmentIds = listOf(segment0, segment1, segment2),
            segmentStepCounts = listOf(3, 4, 2),
            enabledSegmentIndices = listOf(0, 2),
        )
        val backwardState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 2)),
            segmentIds = listOf(segment0, segment1, segment2),
            segmentStepCounts = listOf(3, 4, 2),
            enabledSegmentIndices = listOf(0, 2),
        )

        val forwardAction = resolveTutorialSegmentNavigation(
            state = forwardState,
            sessionId = 1L,
            segmentIndex = 0,
            segmentRoutes = routes,
        )
        val backwardAction = resolveTutorialSegmentNavigation(
            state = backwardState,
            sessionId = 1L,
            segmentIndex = 2,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.NavigateToSegment("seg_2"), forwardAction)
        assertEquals(TutorialSegmentNavigationAction.NavigateToSegment("seg_0"), backwardAction)
    }

    @Test
    fun `returns None when Active cursor segmentIndex is out of bounds`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val overflowState = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = routes.size, stepIndex = 0)),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )

        val overflowAction = resolveTutorialSegmentNavigation(
            state = overflowState,
            sessionId = 1L,
            segmentIndex = 0,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.None, overflowAction)
    }
}
