package com.example.upk.ui.tutorial

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TutorialSegmentHostTest {

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)

    @get:Rule
    val composeRule = createComposeRule()

    private fun createCoordinator(
        segmentStepCounts: List<Int> = listOf(4, 1),
        segments: List<TutorialSegmentDescriptor> = segmentStepCounts.map {
            TutorialSegmentDescriptor(stepCount = it)
        },
        tutorialRepository: FakeTutorialRepository = FakeTutorialRepository(),
        analyticsTracker: FakeAnalyticsTracker = FakeAnalyticsTracker(),
    ): TutorialFlowCoordinatorViewModel = TutorialFlowCoordinatorViewModel(
        flow = testFlow,
        segments = segments,
        completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        analyticsTracker = analyticsTracker,
    )

    private fun setHostContent(
        coordinator: TutorialFlowCoordinatorViewModel,
        segmentIndex: Int,
        segmentRoutes: List<String> = listOf("segment_0", "segment_1"),
        overlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
        onNavigateToSegment: (String) -> Unit = {},
        onExitFlow: () -> Unit = {},
    ) {
        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    coordinator = coordinator,
                    segmentIndex = segmentIndex,
                    segmentRoutes = segmentRoutes,
                    overlayConfig = overlayConfig,
                    onNavigateToSegment = onNavigateToSegment,
                    onExitFlow = onExitFlow,
                ) { controller ->
                    Column {
                        Text("step:${controller.activeStepIndex}")
                        Text(
                            "progress:${controller.progress?.currentStep}/${controller.progress?.totalSteps}",
                        )
                        Text("final:${controller.isFinalStep}")
                        Text("canBack:${controller.canGoBack}")
                        Button(onClick = controller::next) {
                            Text("Next")
                        }
                        Button(onClick = controller::previous) {
                            Text("Previous")
                        }
                        Button(onClick = controller::skip) {
                            Text("Skip")
                        }
                        Button(onClick = controller::onExitAnimationFinished) {
                            Text("FinishExit")
                        }
                    }
                }
            }
        }
    }

    // ---------- Intra-segment & cross-segment navigation ----------

    @Test
    fun nextWithinSegmentAdvancesStepIndexAndProgressWithoutNavigating() {
        val coordinator = createCoordinator(segmentStepCounts = listOf(4, 1))
        val navigatedRoutes = mutableListOf<String>()

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 0,
            onNavigateToSegment = { navigatedRoutes.add(it) },
        )

        composeRule.onNodeWithText("step:0").assertIsDisplayed()
        composeRule.onNodeWithText("progress:1/5").assertIsDisplayed()
        composeRule.onNodeWithText("canBack:false").assertIsDisplayed()

        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("step:1").assertIsDisplayed()
        composeRule.onNodeWithText("progress:2/5").assertIsDisplayed()
        composeRule.onNodeWithText("canBack:true").assertIsDisplayed()
        assertTrue(navigatedRoutes.isEmpty())
    }

    @Test
    fun nextOnLastLocalStepWaitsForFinishExitBeforeNavigatingToNextSegment() {
        val coordinator = createCoordinator(segmentStepCounts = listOf(1, 1))
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 0,
            onNavigateToSegment = { navigatedRoutes.add(it) },
            onExitFlow = { exitCallCount++ },
        )

        composeRule.onNodeWithText("final:false").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("step:null").assertIsDisplayed()
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(0, exitCallCount)

        composeRule.onNodeWithText("FinishExit").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("segment_1"), navigatedRoutes)
        assertEquals(0, exitCallCount)
    }

    @Test
    fun previousOnStepZeroWaitsForFinishExitBeforeNavigatingToPreviousSegmentLastStep() {
        val coordinator = createCoordinator(segmentStepCounts = listOf(4, 1))
        repeat(4) {
            coordinator.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        }
        coordinator.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 1,
            onNavigateToSegment = { navigatedRoutes.add(it) },
            onExitFlow = { exitCallCount++ },
        )

        composeRule.onNodeWithText("final:true").assertIsDisplayed()
        composeRule.onNodeWithText("canBack:true").assertIsDisplayed()

        composeRule.onNodeWithText("Previous").performClick()
        composeRule.waitForIdle()
        assertTrue(navigatedRoutes.isEmpty())

        composeRule.onNodeWithText("FinishExit").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("segment_0"), navigatedRoutes)
        assertEquals(0, exitCallCount)
        assertEquals(
            TutorialCursor(segmentIndex = 0, stepIndex = 3),
            coordinator.uiState.value.activeCursor,
        )
    }

    // ---------- Flow persistence & exit ----------

    @Test
    fun completingFinalSegmentPersistsAndExitsOnlyAfterFinishExit() {
        val tutorialRepository = FakeTutorialRepository()
        val analyticsTracker = FakeAnalyticsTracker()
        val coordinator = createCoordinator(
            segmentStepCounts = listOf(1, 1),
            tutorialRepository = tutorialRepository,
            analyticsTracker = analyticsTracker,
        )
        coordinator.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        coordinator.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 1,
            onNavigateToSegment = { navigatedRoutes.add(it) },
            onExitFlow = { exitCallCount++ },
        )

        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        assertEquals(0, exitCallCount)
        assertEquals(0, tutorialRepository.markCompletedCallCount)

        composeRule.onNodeWithText("FinishExit").performClick()
        composeRule.waitForIdle()

        assertEquals(1, exitCallCount)
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(testFlow.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun skippingFlowPersistsAndExitsAfterFinishExit() {
        val tutorialRepository = FakeTutorialRepository()
        val analyticsTracker = FakeAnalyticsTracker()
        val coordinator = createCoordinator(
            tutorialRepository = tutorialRepository,
            analyticsTracker = analyticsTracker,
        )
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 0,
            onNavigateToSegment = { navigatedRoutes.add(it) },
            onExitFlow = { exitCallCount++ },
        )

        composeRule.onNodeWithText("Skip").performClick()
        composeRule.waitForIdle()
        assertEquals(0, exitCallCount)
        assertEquals(0, tutorialRepository.markCompletedCallCount)

        composeRule.onNodeWithText("FinishExit").performClick()
        composeRule.waitForIdle()

        assertEquals(1, exitCallCount)
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialSkipped(
                flowKey = testFlow.key,
                stepIndex = 1,
            ),
            analyticsTracker.lastLoggedEvent,
        )
    }

    // ---------- Shared session state & conditional segments ----------

    @Test
    fun updatingSessionThroughControllerExposesValueInSessionSnapshot() {
        val sampleKey = TutorialSessionKey(name = "preview_theme", defaultValue = "system")
        val coordinator = createCoordinator()

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    coordinator = coordinator,
                    segmentIndex = 0,
                    segmentRoutes = listOf("segment_0", "segment_1"),
                    onNavigateToSegment = {},
                    onExitFlow = {},
                ) { controller ->
                    Column {
                        Text("session:${controller.session[sampleKey]}")
                        Button(onClick = { controller.updateSession(sampleKey, "dark") }) {
                            Text("SaveSession")
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("session:system").assertIsDisplayed()

        composeRule.onNodeWithText("SaveSession").performClick()

        composeRule.onNodeWithText("session:dark").assertIsDisplayed()
    }

    @Test
    fun skippingDisabledMiddleSegmentNavigatesForwardAcrossThreeSegments() {
        val coordinator = createCoordinator(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 1),
                TutorialSegmentDescriptor(stepCount = 3, isEnabled = { false }),
                TutorialSegmentDescriptor(stepCount = 1),
            ),
        )
        val navigatedRoutes = mutableListOf<String>()

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 0,
            segmentRoutes = listOf("seg_0", "seg_1", "seg_2"),
            onNavigateToSegment = { navigatedRoutes.add(it) },
        )

        composeRule.onNodeWithText("progress:1/2").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("FinishExit").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("seg_2"), navigatedRoutes)
    }

    @Test
    fun providesInitialAndHandoffOverlayConfigThroughCompositionLocal() {
        val coordinator = createCoordinator(segmentStepCounts = listOf(1, 1))
        val providedConfig = TutorialOverlayConfig(
            motion = TutorialMotionSpec(
                settleDelayMs = 80L,
                segmentHandoffSettleDelayMs = 25L,
            ),
        )
        var latestConfig: TutorialOverlayConfig? = null

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    coordinator = coordinator,
                    segmentIndex = 0,
                    segmentRoutes = listOf("segment_0", "segment_1"),
                    overlayConfig = providedConfig,
                    onNavigateToSegment = {},
                    onExitFlow = {},
                ) { controller ->
                    latestConfig = LocalTutorialOverlayConfig.current
                    Button(onClick = controller::next) {
                        Text("Next")
                    }
                    Button(onClick = controller::onExitAnimationFinished) {
                        Text("FinishExit")
                    }
                }
            }
        }

        composeRule.runOnIdle {
            assertEquals(80L, latestConfig?.motion?.settleDelayMs)
        }

        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("FinishExit").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(25L, latestConfig?.motion?.settleDelayMs)
        }
    }
}
