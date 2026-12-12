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
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TutorialSegmentHostTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createCoordinator(
        segmentStepCounts: List<Int> = listOf(4, 1),
        tutorialRepository: FakeTutorialRepository = FakeTutorialRepository(),
        analyticsTracker: FakeAnalyticsTracker = FakeAnalyticsTracker(),
    ): TutorialFlowCoordinatorViewModel = TutorialFlowCoordinatorViewModel(
        flow = TutorialFlow.SETTINGS_APPEARANCE,
        segmentStepCounts = segmentStepCounts,
        completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        analyticsTracker = analyticsTracker,
    )

    private fun setHostContent(
        coordinator: TutorialFlowCoordinatorViewModel,
        segmentIndex: Int,
        segmentRoutes: List<String> = listOf("segment_0", "segment_1"),
        onNavigateToSegment: (String) -> Unit = {},
        onExitFlow: () -> Unit = {},
    ) {
        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    coordinator = coordinator,
                    segmentIndex = segmentIndex,
                    segmentRoutes = segmentRoutes,
                    onNavigateToSegment = onNavigateToSegment,
                    onExitFlow = onExitFlow,
                ) { bindings ->
                    Column {
                        Text(
                            "progress:${bindings.progress.currentStep}/${bindings.progress.totalSteps}",
                        )
                        Text("final:${bindings.isFinalSegment}")
                        Text("canBack:${bindings.canGoBackToPreviousSegment}")
                        Button(onClick = bindings.onSegmentCompleted) {
                            Text("Complete")
                        }
                        Button(onClick = bindings.onPreviousSegment) {
                            Text("Previous")
                        }
                        Button(onClick = bindings.onSkipped) {
                            Text("Skip")
                        }
                        Button(onClick = { bindings.onStepChanged(2) }) {
                            Text("JumpStep")
                        }
                    }
                }
            }
        }
    }

    // ---------- Segment navigation & bindings ----------

    @Test
    fun completingNonFinalSegmentInvokesOnNavigateToSegmentWithNextRoute() {
        val coordinator = createCoordinator()
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 0,
            onNavigateToSegment = { navigatedRoutes.add(it) },
            onExitFlow = { exitCallCount++ },
        )

        composeRule.onNodeWithText("final:false").assertIsDisplayed()
        composeRule.onNodeWithText("canBack:false").assertIsDisplayed()

        composeRule.onNodeWithText("Complete").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("segment_1"), navigatedRoutes)
        assertEquals(0, exitCallCount)
    }

    @Test
    fun requestingPreviousSegmentOnSecondSegmentInvokesOnNavigateToSegmentWithPreviousRoute() {
        val coordinator = createCoordinator()
        coordinator.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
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

        assertEquals(listOf("segment_0"), navigatedRoutes)
        assertEquals(0, exitCallCount)
        assertTrue(coordinator.uiState.value.enterAtLastStep)
    }

    @Test
    fun stepChangedUpdatesProgressBinding() {
        val coordinator = createCoordinator()

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 0,
        )

        composeRule.onNodeWithText("progress:1/5").assertIsDisplayed()

        composeRule.onNodeWithText("JumpStep").performClick()

        composeRule.onNodeWithText("progress:3/5").assertIsDisplayed()
    }

    // ---------- Flow persistence & exit ----------

    @Test
    fun completingFinalSegmentPersistsAndInvokesOnExitFlow() {
        val tutorialRepository = FakeTutorialRepository()
        val analyticsTracker = FakeAnalyticsTracker()
        val coordinator = createCoordinator(
            tutorialRepository = tutorialRepository,
            analyticsTracker = analyticsTracker,
        )
        coordinator.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        setHostContent(
            coordinator = coordinator,
            segmentIndex = 1,
            onNavigateToSegment = { navigatedRoutes.add(it) },
            onExitFlow = { exitCallCount++ },
        )

        composeRule.onNodeWithText("Complete").performClick()
        composeRule.waitForIdle()

        assertEquals(1, exitCallCount)
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = TutorialFlow.SETTINGS_APPEARANCE.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun skippingFlowPersistsAndInvokesOnExitFlow() {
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

        assertEquals(1, exitCallCount)
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialSkipped(
                flowKey = TutorialFlow.SETTINGS_APPEARANCE.key,
                stepIndex = 1,
            ),
            analyticsTracker.lastLoggedEvent,
        )
    }
}
