package com.example.upk.ui.tutorial

import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.domain.tutorial.TutorialSessionKey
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
        segments: List<TutorialSegmentDescriptor> = segmentStepCounts.map {
            TutorialSegmentDescriptor(stepCount = it)
        },
    ): TutorialFlowCoordinatorViewModel = TutorialFlowCoordinatorViewModel(
        flow = flow,
        segments = segments,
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
        assertFalse(state.isSegmentTransition)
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
        assertFalse(state.isSegmentTransition)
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
        assertTrue(state.isSegmentTransition)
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
        assertFalse(state.isSegmentTransition)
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
        assertTrue(state.isSegmentTransition)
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
        assertFalse(state.isSegmentTransition)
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

    // ---------- Shared session state ----------

    @Test
    fun `UpdateSessionValue stores value in session and ClearSessionValue removes it`() {
        val sampleKey = TutorialSessionKey(name = "selected_theme", defaultValue = "system")
        val viewModel = createViewModel()

        viewModel.onIntent(TutorialFlowIntent.UpdateSessionValue(key = sampleKey, value = "dark"))
        assertEquals("dark", viewModel.uiState.value.session[sampleKey])
        assertTrue(sampleKey in viewModel.uiState.value.session)

        viewModel.onIntent(TutorialFlowIntent.ClearSessionValue(key = sampleKey))
        assertEquals("system", viewModel.uiState.value.session[sampleKey])
        assertFalse(sampleKey in viewModel.uiState.value.session)
    }

    @Test
    fun `session updates are ignored while persisting or after exit`() = runTest {
        val sampleKey = TutorialSessionKey<String>(name = "selected_theme")
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(1))
        viewModel.onIntent(TutorialFlowIntent.FlowSkipped)

        viewModel.onIntent(TutorialFlowIntent.UpdateSessionValue(key = sampleKey, value = "dark"))
        assertNull(viewModel.uiState.value.session[sampleKey])

        gate.complete(Unit)
        viewModel.onIntent(TutorialFlowIntent.UpdateSessionValue(key = sampleKey, value = "light"))
        assertNull(viewModel.uiState.value.session[sampleKey])
    }

    // ---------- Conditional segments ----------

    @Test(expected = IllegalArgumentException::class)
    fun `all segments disabled throws IllegalArgumentException`() {
        createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 2, isEnabled = { false }),
                TutorialSegmentDescriptor(stepCount = 1, isEnabled = { false }),
            ),
        )
    }

    @Test
    fun `middle disabled segment is skipped forward and backward and excluded from totalSteps`() {
        val viewModel = createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 3),
                TutorialSegmentDescriptor(stepCount = 4, isEnabled = { false }),
                TutorialSegmentDescriptor(stepCount = 2),
            ),
        )

        assertEquals(0, viewModel.uiState.value.activeSegmentIndex)
        assertEquals(5, viewModel.uiState.value.totalSteps)
        assertEquals(TutorialProgress(currentStep = 1, totalSteps = 5), viewModel.uiState.value.progress)

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
        val afterForward = viewModel.uiState.value
        assertEquals(2, afterForward.activeSegmentIndex)
        assertEquals(4, afterForward.currentGlobalStep)
        assertTrue(afterForward.isFinalSegment)

        viewModel.onIntent(TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 2))
        val afterBackward = viewModel.uiState.value
        assertEquals(0, afterBackward.activeSegmentIndex)
        assertEquals(2, afterBackward.localStepIndex)
        assertEquals(3, afterBackward.currentGlobalStep)
        assertTrue(afterBackward.enterAtLastStep)
    }

    @Test
    fun `first disabled segment initializes at first enabled segment with canGoBack false`() {
        val viewModel = createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 4, isEnabled = { false }),
                TutorialSegmentDescriptor(stepCount = 2),
                TutorialSegmentDescriptor(stepCount = 1),
            ),
        )

        val state = viewModel.uiState.value
        assertEquals(1, state.activeSegmentIndex)
        assertEquals(3, state.totalSteps)
        assertEquals(1, state.currentGlobalStep)
        assertFalse(state.canGoBack)
        assertFalse(state.hasPreviousEnabledSegment(1))
    }

    @Test
    fun `last disabled segment completes flow from previous enabled segment`() = runTest {
        val viewModel = createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 3),
                TutorialSegmentDescriptor(stepCount = 2, isEnabled = { false }),
            ),
        )
        assertTrue(viewModel.uiState.value.isFinalSegment)
        assertTrue(viewModel.uiState.value.isLastEnabledSegment(0))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))

        val finalState = viewModel.uiState.value
        assertTrue(finalState.isFlowExited)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = TutorialFlow.SETTINGS_APPEARANCE.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `UpdateSessionValue dynamically toggles future segment and recalculates progress`() = runTest {
        val includeBonusKey = TutorialSessionKey(name = "include_bonus", defaultValue = false)
        val viewModel = createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 2),
                TutorialSegmentDescriptor(
                    stepCount = 3,
                    isEnabled = { session -> session.getOrDefault(includeBonusKey, false) },
                ),
            ),
        )
        assertEquals(2, viewModel.uiState.value.totalSteps)
        assertTrue(viewModel.uiState.value.isLastEnabledSegment(0))

        viewModel.onIntent(
            TutorialFlowIntent.UpdateSessionValue(key = includeBonusKey, value = true),
        )
        assertEquals(5, viewModel.uiState.value.totalSteps)
        assertFalse(viewModel.uiState.value.isLastEnabledSegment(0))

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
        val secondState = viewModel.uiState.value
        assertEquals(1, secondState.activeSegmentIndex)
        assertEquals(3, secondState.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 3, totalSteps = 5), secondState.progress)
    }

    // ---------- Segment handoff state ----------

    @Test
    fun `isSegmentTransition remains true during StepChanged after cross-segment handoff`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 2))
        assertFalse(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
        assertTrue(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.StepChanged(segmentIndex = 1, localStepIndex = 0))
        assertTrue(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 1))
        assertTrue(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.StepChanged(segmentIndex = 0, localStepIndex = 2))
        assertTrue(viewModel.uiState.value.isSegmentTransition)
    }
}
