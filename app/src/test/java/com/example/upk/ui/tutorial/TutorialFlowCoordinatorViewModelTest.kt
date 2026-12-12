package com.example.upk.ui.tutorial

import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.ui.tutorial.TutorialProgress
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import com.example.upk.ui.app.FakeAnalyticsTracker
import com.example.upk.ui.app.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TutorialFlowCoordinatorViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var tutorialRepository: FakeTutorialRepository
    private lateinit var analyticsTracker: FakeAnalyticsTracker

    @Before
    fun setUp() {
        tutorialRepository = FakeTutorialRepository()
        analyticsTracker = FakeAnalyticsTracker()
    }

    private fun createViewModel(
        flow: TutorialFlow = TutorialFlow.SETTINGS_APPEARANCE,
        segmentStepCounts: List<Int> = listOf(4, 1),
    ): TutorialFlowCoordinatorViewModel = TutorialFlowCoordinatorViewModel(
        flow = flow,
        segmentStepCounts = segmentStepCounts,
        completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        analyticsTracker = analyticsTracker,
    )

    // ---------- Initialization & validation ----------

    @Test
    fun `initial state sets first segment, step 1 of totalSteps, and cannot go back`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        val state = viewModel.uiState.value

        assertEquals(0, state.activeSegmentIndex)
        assertEquals(0, state.localStepIndex)
        assertEquals(5, state.totalSteps)
        assertEquals(1, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 1, totalSteps = 5), state.progress)
        assertFalse(state.canGoBack)
        assertFalse(state.isFinalSegment)
        assertFalse(state.enterAtLastStep)
        assertFalse(state.isPersisting)
        assertFalse(state.isFlowExited)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty segmentStepCounts throws IllegalArgumentException`() {
        createViewModel(segmentStepCounts = emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `segmentStepCounts containing zero throws IllegalArgumentException`() {
        createViewModel(segmentStepCounts = listOf(4, 0))
    }

    // ---------- Step & segment progression ----------

    @Test
    fun `StepChanged updates global progress and enables canGoBack after step 1`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.StepChanged(segmentIndex = 0, localStepIndex = 2))

        val state = viewModel.uiState.value
        assertEquals(2, state.localStepIndex)
        assertEquals(3, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 3, totalSteps = 5), state.progress)
        assertTrue(state.canGoBack)
        assertFalse(state.enterAtLastStep)
    }

    @Test
    fun `StepChanged for inactive segment is ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.StepChanged(segmentIndex = 1, localStepIndex = 0))

        val state = viewModel.uiState.value
        assertEquals(0, state.activeSegmentIndex)
        assertEquals(0, state.localStepIndex)
        assertEquals(1, state.currentGlobalStep)
    }

    @Test
    fun `non-final SegmentCompleted advances to next segment without persisting completion`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))

        val state = viewModel.uiState.value
        assertEquals(1, state.activeSegmentIndex)
        assertEquals(0, state.localStepIndex)
        assertEquals(5, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 5, totalSteps = 5), state.progress)
        assertTrue(state.isFinalSegment)
        assertTrue(state.canGoBack)
        assertFalse(state.enterAtLastStep)
        assertFalse(state.isFlowExited)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
        assertEquals(0, analyticsTracker.logEventCallCount)
    }

    @Test
    fun `SegmentCompleted for inactive segment is ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 1))

        val state = viewModel.uiState.value
        assertEquals(0, state.activeSegmentIndex)
        assertFalse(state.isFlowExited)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    // ---------- Backward navigation ----------

    @Test
    fun `PreviousSegmentRequested returns to previous segment last step with enterAtLastStep true`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 2))
        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 1))

        val state = viewModel.uiState.value
        assertEquals(0, state.activeSegmentIndex)
        assertEquals(3, state.localStepIndex)
        assertEquals(4, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 4, totalSteps = 6), state.progress)
        assertTrue(state.enterAtLastStep)
        assertFalse(state.isFinalSegment)
    }

    @Test
    fun `PreviousSegmentRequested on first segment is ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 0))

        val state = viewModel.uiState.value
        assertEquals(0, state.activeSegmentIndex)
        assertEquals(0, state.localStepIndex)
        assertFalse(state.enterAtLastStep)
    }

    @Test
    fun `PreviousSegmentRequested for inactive segment is ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))
        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 0))

        val state = viewModel.uiState.value
        assertEquals(1, state.activeSegmentIndex)
        assertFalse(state.enterAtLastStep)
    }

    // ---------- Completion persistence & race fix ----------

    @Test
    fun `completing final segment awaits persistence before exiting and logs TutorialCompleted`() = runTest {
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))
        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 1))

        assertTrue(viewModel.uiState.value.isPersisting)
        assertFalse(viewModel.uiState.value.isFlowExited)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(0, analyticsTracker.logEventCallCount)

        gate.complete(Unit)

        val finalState = viewModel.uiState.value
        assertFalse(finalState.isPersisting)
        assertTrue(finalState.isFlowExited)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.version, tutorialRepository.lastMarkedVersion)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = TutorialFlow.SETTINGS_APPEARANCE.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `duplicate completion or skip while persisting is ignored`() = runTest {
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(1))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.FlowSkipped)

        assertEquals(1, tutorialRepository.markCompletedCallCount)

        gate.complete(Unit)

        assertTrue(viewModel.uiState.value.isFlowExited)
        assertEquals(1, analyticsTracker.logEventCallCount)
    }

    @Test
    fun `completing final segment still exits when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel(segmentStepCounts = listOf(1))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))

        val state = viewModel.uiState.value
        assertFalse(state.isPersisting)
        assertTrue(state.isFlowExited)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = TutorialFlow.SETTINGS_APPEARANCE.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    // ---------- Skip persistence & analytics ----------

    @Test
    fun `skipping flow awaits persistence before exiting and logs TutorialSkipped with global step`() = runTest {
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))
        viewModel.onIntent(TutorialFlowIntent.StepChanged(segmentIndex = 0, localStepIndex = 2))

        viewModel.onIntent(TutorialFlowIntent.FlowSkipped)

        assertTrue(viewModel.uiState.value.isPersisting)
        assertFalse(viewModel.uiState.value.isFlowExited)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertNull(analyticsTracker.lastLoggedEvent)

        gate.complete(Unit)

        val finalState = viewModel.uiState.value
        assertFalse(finalState.isPersisting)
        assertTrue(finalState.isFlowExited)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialSkipped(
                flowKey = TutorialFlow.SETTINGS_APPEARANCE.key,
                stepIndex = 3,
            ),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `skipping flow still exits when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.FlowSkipped)

        val state = viewModel.uiState.value
        assertFalse(state.isPersisting)
        assertTrue(state.isFlowExited)
        assertEquals(
            AppAnalyticsEvent.TutorialSkipped(
                flowKey = TutorialFlow.SETTINGS_APPEARANCE.key,
                stepIndex = 1,
            ),
            analyticsTracker.lastLoggedEvent,
        )
    }
}
