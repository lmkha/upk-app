package com.example.upk.ui.tutorial

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialSegmentNavigationTest {

    // ---------- TutorialFlowGraphConfig validation ----------

    @Test
    fun `config accepts matching non-empty segment routes and step counts`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val stepCounts = listOf(4, 1)

        val config = TutorialFlowGraphConfig(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = routes,
            segmentStepCounts = stepCounts,
        )

        assertEquals(TutorialFlow.SETTINGS_APPEARANCE, config.flow)
        assertEquals(Destination.SettingsGraph.AppearanceTutorialGraph, config.graphRoute)
        assertEquals(routes, config.segmentRoutes)
        assertEquals(stepCounts, config.segmentStepCounts)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty segmentRoutes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = emptyList(),
            segmentStepCounts = emptyList(),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mismatched segmentRoutes and segmentStepCounts sizes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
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
            flow = TutorialFlow.SETTINGS_APPEARANCE,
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
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            ),
            segmentStepCounts = listOf(4, 1),
        )
    }

    // ---------- Segment navigation resolution ----------

    @Test
    fun `returns None when active segment matches current segment and flow has not exited`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowUiState(
            activeSegmentIndex = 0,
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
            activeSegmentIndex = 1,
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
            activeSegmentIndex = 0,
            segmentStepCounts = listOf(4, 1),
            enterAtLastStep = true,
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
            activeSegmentIndex = 2,
            segmentStepCounts = listOf(2, 3, 1),
        )
        val backwardState = TutorialFlowUiState(
            activeSegmentIndex = 0,
            segmentStepCounts = listOf(2, 3, 1),
            enterAtLastStep = true,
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
    fun `returns ExitFlow when isFlowExited is true on active segment`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowUiState(
            activeSegmentIndex = 1,
            segmentStepCounts = listOf(4, 1),
            isFlowExited = true,
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
            segmentIndex = 1,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.ExitFlow, action)
    }

    @Test
    fun `prioritizes ExitFlow over NavigateToSegment when flow has exited`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val state = TutorialFlowUiState(
            activeSegmentIndex = 1,
            segmentStepCounts = listOf(4, 1),
            isFlowExited = true,
        )

        val action = resolveTutorialSegmentNavigation(
            state = state,
            segmentIndex = 0,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.ExitFlow, action)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mismatched segmentRoutes and segmentConditions sizes throws IllegalArgumentException`() {
        TutorialFlowGraphConfig(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            segmentRoutes = listOf(
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            segmentStepCounts = listOf(4, 1),
            segmentConditions = listOf(AlwaysEnabledTutorialSegmentCondition),
        )
    }

    @Test
    fun `resolves navigation skipping disabled middle segment forward and backward`() {
        val routes = listOf("seg_0", "seg_1", "seg_2")
        val forwardState = TutorialFlowUiState(
            activeSegmentIndex = 2,
            segmentStepCounts = listOf(3, 4, 2),
            enabledSegmentIndices = listOf(0, 2),
        )
        val backwardState = TutorialFlowUiState(
            activeSegmentIndex = 0,
            segmentStepCounts = listOf(3, 4, 2),
            enabledSegmentIndices = listOf(0, 2),
            enterAtLastStep = true,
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
    fun `returns None when activeSegmentIndex is out of bounds`() {
        val routes = listOf(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
        )
        val negativeState = TutorialFlowUiState(
            activeSegmentIndex = -1,
            segmentStepCounts = listOf(4, 1),
        )
        val overflowState = TutorialFlowUiState(
            activeSegmentIndex = routes.size,
            segmentStepCounts = listOf(4, 1),
        )

        val negativeAction = resolveTutorialSegmentNavigation(
            state = negativeState,
            segmentIndex = 0,
            segmentRoutes = routes,
        )
        val overflowAction = resolveTutorialSegmentNavigation(
            state = overflowState,
            segmentIndex = 0,
            segmentRoutes = routes,
        )

        assertEquals(TutorialSegmentNavigationAction.None, negativeAction)
        assertEquals(TutorialSegmentNavigationAction.None, overflowAction)
    }
}
