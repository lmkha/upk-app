package com.example.upk.ui.tutorial

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialSegmentNavigationTest {

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)

    // ---------- TutorialFlowGraphConfig validation ----------

    @Test
    fun `config accepts matching non-empty segment routes and step counts`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val stepCounts = listOf(4, 1)

        val config = TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = routes,
            segmentStepCounts = stepCounts,
        )

        assertEquals(testFlow, config.flow)
        assertEquals(Destination.SettingsGraph.AppearanceTutorialGraph, config.graphRoute)
        assertEquals(routes, config.segmentRoutes)
        assertEquals(stepCounts, config.segmentStepCounts)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty segmentRoutes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = emptyList(),
            segmentStepCounts = emptyList(),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mismatched segmentRoutes and segmentStepCounts sizes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentStepCounts = listOf(4),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `non-positive step count throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentStepCounts = listOf(4, 0),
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
            segmentStepCounts = listOf(4, 1),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mismatched segmentRoutes and segmentConditions sizes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentStepCounts = listOf(4, 1),
            segmentConditions = listOf(AlwaysEnabledTutorialSegmentCondition),
        )
    }

    // ---------- Segment navigation resolution ----------

    @Test
    fun `returns None when Active cursor matches current segment`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
            segmentStepCounts = listOf(4, 1),
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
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
        val state = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 1, stepIndex = 0)),
            segmentStepCounts = listOf(4, 1),
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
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
        val state = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 3)),
            segmentStepCounts = listOf(4, 1),
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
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
        val forwardState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 2, stepIndex = 0)),
            segmentStepCounts = listOf(2, 3, 1),
        )
        val backwardState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 1)),
            segmentStepCounts = listOf(2, 3, 1),
        )

        val forwardAction = resolveTutorialSegmentNavigation(
            state = forwardState,
            segmentIndex = 1,
            segmentRoutes = routes,
        )
        val backwardAction = resolveTutorialSegmentNavigation(
            state = backwardState,
            segmentIndex = 1,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.NavigateToSegment("seg_2"), forwardAction)
        assertEquals(TutorialSegmentNavigationAction.NavigateToSegment("seg_0"), backwardAction)
    }

    @Test
    fun `returns None during Exiting and Persisting phases`() {
        val routes = listOf("seg_0", "seg_1")
        val exitingMoveState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Exiting(
                fromSegmentIndex = 0,
                fromStepIndex = 3,
                pending = TutorialPendingTransition.MoveTo(
                    target = TutorialCursor(segmentIndex = 1, stepIndex = 0),
                ),
            ),
            segmentStepCounts = listOf(4, 1),
        )
        val exitingCompleteState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Exiting(
                fromSegmentIndex = 1,
                fromStepIndex = 0,
                pending = TutorialPendingTransition.CompleteFlow,
            ),
            segmentStepCounts = listOf(4, 1),
        )
        val persistingState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Persisting,
            segmentStepCounts = listOf(4, 1),
        )

        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(exitingMoveState, segmentIndex = 0, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(exitingCompleteState, segmentIndex = 1, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.None,
            resolveTutorialSegmentNavigation(persistingState, segmentIndex = 1, segmentRoutes = routes),
        )
    }

    @Test
    fun `returns ExitFlow when phase is Exited`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowUiState(
            phase = TutorialFlowPhase.Exited,
            segmentStepCounts = listOf(4, 1),
        )

        assertEquals(
            TutorialSegmentNavigationAction.ExitFlow,
            resolveTutorialSegmentNavigation(state = state, segmentIndex = 0, segmentRoutes = routes),
        )
        assertEquals(
            TutorialSegmentNavigationAction.ExitFlow,
            resolveTutorialSegmentNavigation(state = state, segmentIndex = 1, segmentRoutes = routes),
        )
    }

    @Test
    fun `resolves navigation skipping disabled middle segment forward and backward`() {
        val routes = listOf("seg_0", "seg_1", "seg_2")
        val forwardState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 2, stepIndex = 0)),
            segmentStepCounts = listOf(3, 4, 2),
            enabledSegmentIndices = listOf(0, 2),
        )
        val backwardState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 2)),
            segmentStepCounts = listOf(3, 4, 2),
            enabledSegmentIndices = listOf(0, 2),
        )

        val forwardAction = resolveTutorialSegmentNavigation(
            state = forwardState,
            segmentIndex = 0,
            segmentRoutes = routes,
        )
        val backwardAction = resolveTutorialSegmentNavigation(
            state = backwardState,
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
        val overflowState = TutorialFlowUiState(
            phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = routes.size, stepIndex = 0)),
            segmentStepCounts = listOf(4, 1),
        )

        val overflowAction = resolveTutorialSegmentNavigation(
            state = overflowState,
            segmentIndex = 0,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.None, overflowAction)
    }
}
