package com.example.upk.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.TutorialSegmentEntry
import com.example.upk.core.ui.tutorial.effect.TutorialScrimEffect
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

private class FakeEntry(
    override val id: TutorialSegmentId,
    override val stepCount: Int,
) : TutorialSegmentEntry {
    @Composable
    override fun Content(modifier: Modifier) = Unit
}

class TutorialFlowGraphDslTest {

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)
    private val settingsId = TutorialSegmentId("settings")
    private val homeId = TutorialSegmentId("home")

    // ---------- Segment ordering and config derivation ----------

    @Test
    fun `builds config and derives startDestination from first declared segment`() {
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            entry = FakeEntry(id = settingsId, stepCount = 4),
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            entry = FakeEntry(id = homeId, stepCount = 1),
        )

        val definition = builder.build()

        assertEquals(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            definition.startDestination,
        )
        assertEquals(
            TutorialFlowGraphConfig(
                flow = testFlow,
                graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
                segmentRoutes = listOf(
                    Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                    Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
                ),
                segmentDescriptors = listOf(
                    TutorialSegmentDescriptor(id = settingsId, stepCount = 4),
                    TutorialSegmentDescriptor(id = homeId, stepCount = 1),
                ),
            ),
            definition.config,
        )
        assertEquals(
            listOf(
                TutorialSegmentSpec(
                    index = 0,
                    id = settingsId,
                    route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                    stepCount = 4,
                ),
                TutorialSegmentSpec(
                    index = 1,
                    id = homeId,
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
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 3,
            id = settingsId,
        )

        val definition = builder.build()

        assertEquals(
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            definition.startDestination,
        )
        assertEquals(listOf(3), definition.config.segmentDescriptors.map { it.stepCount })
        assertEquals(
            listOf(
                TutorialSegmentSpec(
                    index = 0,
                    id = settingsId,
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
            flow = testFlow,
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
        assertEquals(listOf(2, 4, 1), definition.config.segmentDescriptors.map { it.stepCount })
    }

    // ---------- Validation ----------

    @Test(expected = IllegalArgumentException::class)
    fun `building without segments throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )

        builder.build()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zero step count throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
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
            flow = testFlow,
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
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
            id = settingsId,
        )

        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 1,
            id = homeId,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate segment id throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            entry = FakeEntry(id = settingsId, stepCount = 4),
        )

        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            entry = FakeEntry(id = settingsId, stepCount = 1),
        )
    }

    // ---------- Conditional segments ----------

    @Test
    fun `derives startDestination from first enabled segment when leading segment is disabled`() {
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
            isEnabled = { false },
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            stepCount = 1,
        )

        val definition = builder.build()

        assertEquals(
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            definition.startDestination,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `building when all segments are initially disabled throws IllegalArgumentException`() {
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
            isEnabled = { false },
        )

        builder.build()
    }

    @Test
    fun `propagates segment conditions into config descriptors`() {
        val bonusKey = TutorialSessionKey(name = "bonus", defaultValue = false)
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            entry = FakeEntry(id = settingsId, stepCount = 4),
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            entry = FakeEntry(id = homeId, stepCount = 2),
            isEnabled = { session -> session.getOrDefault(bonusKey, false) },
        )

        val definition = builder.build()
        val descriptors = definition.config.segmentDescriptors

        assertEquals(2, descriptors.size)
        assertEquals(settingsId, descriptors[0].id)
        assertEquals(4, descriptors[0].stepCount)
        assertEquals(true, descriptors[0].isEnabled.isEnabled(TutorialSessionSnapshot.Empty))
        assertEquals(homeId, descriptors[1].id)
        assertEquals(2, descriptors[1].stepCount)
        assertEquals(false, descriptors[1].isEnabled.isEnabled(TutorialSessionSnapshot.Empty))
        assertEquals(
            true,
            descriptors[1].isEnabled.isEnabled(
                TutorialSessionSnapshot.Empty.withValue(bonusKey, true),
            ),
        )
    }

    // ---------- Overlay config inheritance & per-segment override ----------

    @Test
    fun `segments inherit flow overlayConfig unless overridden per segment`() {
        val flowConfig = TutorialOverlayConfig(
            scrimEffect = TutorialScrimEffect.Fade,
            motion = TutorialMotionSpec(enterDurationMs = 200),
        )
        val segmentOverride = TutorialOverlayConfig(
            scrimEffect = TutorialScrimEffect.ExpandFromTarget,
            motion = TutorialMotionSpec.Instant,
        )
        val builder = TutorialFlowGraphBuilder(
            flow = testFlow,
            graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
            defaultOverlayConfig = flowConfig,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = 4,
        )
        builder.registerSegmentSpec(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            stepCount = 1,
            overlayConfig = segmentOverride,
        )

        val definition = builder.build()

        assertEquals(
            listOf(flowConfig, segmentOverride),
            definition.config.segmentOverlayConfigs,
        )
        assertEquals(flowConfig, definition.segments[0].overlayConfig)
        assertEquals(segmentOverride, definition.segments[1].overlayConfig)
    }
}
