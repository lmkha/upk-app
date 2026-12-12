package com.example.upk.ui.tutorial

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialFlowGraphDslTest {

    // ---------- Segment ordering and config derivation ----------

    @Test
    fun `builds config and derives startDestination from first declared segment`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            stepCount = 1,
        )

        val definition = builder.build()

        assertEquals(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            definition.startDestination,
        )
        assertEquals(
            TutorialFlowGraphConfig(
                flow = TutorialFlow.SETTINGS_APPEARANCE,
                graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
                segmentRoutes = listOf(
                    Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                    Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
                ),
                segmentStepCounts = listOf(4, 1),
            ),
            definition.config,
        )
        assertEquals(
            listOf(
                TutorialSegmentSpec(
                    index = 0,
                    route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                    stepCount = 4,
                ),
                TutorialSegmentSpec(
                    index = 1,
                    route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
                    stepCount = 1,
                ),
            ),
            definition.segments,
        )
    }

    @Test
    fun `supports single-segment flow`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 3,
        )

        val definition = builder.build()

        assertEquals(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            definition.startDestination,
        )
        assertEquals(listOf(3), definition.config.segmentStepCounts)
        assertEquals(
            listOf(
                TutorialSegmentSpec(
                    index = 0,
                    route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                    stepCount = 3,
                ),
            ),
            definition.segments,
        )
    }

    @Test
    fun `assigns sequential indices across three segments in declaration order`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.MainGraph.Home,
            stepCount = 2,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            stepCount = 1,
        )

        val definition = builder.build()

        assertEquals(Destination.MainGraph.Home, definition.startDestination)
        assertEquals(listOf(0, 1, 2), definition.segments.map { it.index })
        assertEquals(
            listOf(
                Destination.MainGraph.Home,
                Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            ),
            definition.config.segmentRoutes,
        )
        assertEquals(listOf(2, 4, 1), definition.config.segmentStepCounts)
    }

    // ---------- Validation ----------

    @Test(expected = IllegalArgumentException::class)
    fun `building without segments throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )

        builder.build()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zero step count throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )

        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 0,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative step count throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )

        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = -2,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate segment route throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = TutorialFlow.SETTINGS_APPEARANCE,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
        )

        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 1,
        )
    }
}
