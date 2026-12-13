package com.example.upk.ui.tutorial

import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.ui.tutorial.model.TutorialProgress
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

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)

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
        flow: TutorialFlow = testFlow,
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
    fun `initial state sets Active cursor at first enabled segment step 0`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        val state = viewModel.uiState.value

        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)), state.phase)
        assertEquals(0, state.activeStepIndexFor(0))
        assertNull(state.activeStepIndexFor(1))
        assertEquals(5, state.totalSteps)
        assertEquals(1, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 1, totalSteps = 5), state.progress)
        assertFalse(state.canGoBack)
        assertFalse(state.isFinalStep)
        assertFalse(state.isSegmentTransition)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty segmentStepCounts throws IllegalArgumentException`() {
        createViewModel(segmentStepCounts = emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `segmentStepCounts containing zero throws IllegalArgumentException`() {
        createViewModel(segmentStepCounts = listOf(4, 0))
    }

    // ---------- Intra-segment & cross-segment progression ----------

    @Test
    fun `NextRequested within segment advances cursor stepIndex and enables canGoBack`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))

        val state = viewModel.uiState.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 2)), state.phase)
        assertEquals(2, state.activeStepIndexFor(0))
        assertEquals(3, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 3, totalSteps = 5), state.progress)
        assertTrue(state.canGoBack)
        assertFalse(state.isFinalStep)
        assertFalse(state.isSegmentTransition)
    }

    @Test
    fun `NextRequested and PreviousRequested for inactive segment are ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 1))
        viewModel.onIntent(TutorialFlowIntent.PreviousRequested(segmentIndex = 1))

        val state = viewModel.uiState.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)), state.phase)
        assertEquals(1, state.currentGlobalStep)
    }

    @Test
    fun `NextRequested on final local step of non-final segment enters Exiting until ExitAnimationFinished`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))
        repeat(3) {
            viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        }
        assertFalse(viewModel.uiState.value.isFinalStep)

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))

        val exitingState = viewModel.uiState.value
        assertEquals(
            TutorialFlowPhase.Exiting(
                fromSegmentIndex = 0,
                fromStepIndex = 3,
                pending = TutorialPendingTransition.MoveTo(
                    target = TutorialCursor(segmentIndex = 1, stepIndex = 0),
                ),
            ),
            exitingState.phase,
        )
        assertNull(exitingState.activeStepIndexFor(0))
        assertFalse(exitingState.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        val nextState = viewModel.uiState.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 1, stepIndex = 0)), nextState.phase)
        assertEquals(0, nextState.activeStepIndexFor(1))
        assertEquals(5, nextState.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 5, totalSteps = 5), nextState.progress)
        assertTrue(nextState.isFinalStep)
        assertTrue(nextState.canGoBack)
        assertTrue(nextState.isSegmentTransition)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    // ---------- Backward navigation ----------

    @Test
    fun `PreviousRequested within segment decrements stepIndex`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.PreviousRequested(segmentIndex = 0))

        val state = viewModel.uiState.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 1)), state.phase)
        assertEquals(2, state.currentGlobalStep)
        assertTrue(state.canGoBack)
    }

    @Test
    fun `PreviousRequested on step 0 returns to previous segment last step after ExitAnimationFinished`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 2))
        repeat(4) {
            viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        }
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.PreviousRequested(segmentIndex = 1))

        val exitingState = viewModel.uiState.value
        assertEquals(
            TutorialFlowPhase.Exiting(
                fromSegmentIndex = 1,
                fromStepIndex = 0,
                pending = TutorialPendingTransition.MoveTo(
                    target = TutorialCursor(segmentIndex = 0, stepIndex = 3),
                ),
            ),
            exitingState.phase,
        )

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 1))

        val state = viewModel.uiState.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 3)), state.phase)
        assertEquals(4, state.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 4, totalSteps = 6), state.progress)
        assertTrue(state.isSegmentTransition)
        assertFalse(state.isFinalStep)
    }

    @Test
    fun `PreviousRequested on first enabled segment step 0 is ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.PreviousRequested(segmentIndex = 0))

        assertEquals(
            TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
            viewModel.uiState.value.phase,
        )
    }

    @Test
    fun `ExitAnimationFinished for mismatched segment is ignored`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(1, 1))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 1))

        assertTrue(viewModel.uiState.value.phase is TutorialFlowPhase.Exiting)
    }

    // ---------- Completion & skip persistence ----------

    @Test
    fun `completing final segment awaits persistence after ExitAnimationFinished and logs TutorialCompleted`() = runTest {
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(1, 1))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))
        assertTrue(viewModel.uiState.value.isFinalStep)

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 1))
        assertEquals(
            TutorialFlowPhase.Exiting(
                fromSegmentIndex = 1,
                fromStepIndex = 0,
                pending = TutorialPendingTransition.CompleteFlow,
            ),
            viewModel.uiState.value.phase,
        )
        assertEquals(0, tutorialRepository.markCompletedCallCount)

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 1))

        assertEquals(TutorialFlowPhase.Persisting, viewModel.uiState.value.phase)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(0, analyticsTracker.logEventCallCount)

        gate.complete(Unit)

        assertEquals(TutorialFlowPhase.Exited, viewModel.uiState.value.phase)
        assertEquals(testFlow.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(testFlow.version, tutorialRepository.lastMarkedVersion)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `duplicate intents while Exiting or Persisting are ignored`() = runTest {
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(1))

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.SkipRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        assertEquals(TutorialFlowPhase.Persisting, viewModel.uiState.value.phase)
        assertEquals(1, tutorialRepository.markCompletedCallCount)

        gate.complete(Unit)

        assertEquals(TutorialFlowPhase.Exited, viewModel.uiState.value.phase)
        assertEquals(1, analyticsTracker.logEventCallCount)
    }

    @Test
    fun `completing final segment still exits when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel(segmentStepCounts = listOf(1))

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        assertEquals(TutorialFlowPhase.Exited, viewModel.uiState.value.phase)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `skipping flow captures global step during Exiting, awaits persistence, and logs TutorialSkipped`() = runTest {
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))

        viewModel.onIntent(TutorialFlowIntent.SkipRequested(segmentIndex = 0))
        assertEquals(
            TutorialFlowPhase.Exiting(
                fromSegmentIndex = 0,
                fromStepIndex = 2,
                pending = TutorialPendingTransition.SkipFlow(globalStepAtSkip = 3),
            ),
            viewModel.uiState.value.phase,
        )
        assertEquals(0, tutorialRepository.markCompletedCallCount)

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        assertEquals(TutorialFlowPhase.Persisting, viewModel.uiState.value.phase)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertNull(analyticsTracker.lastLoggedEvent)

        gate.complete(Unit)

        assertEquals(TutorialFlowPhase.Exited, viewModel.uiState.value.phase)
        assertEquals(1, analyticsTracker.logEventCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialSkipped(
                flowKey = testFlow.key,
                stepIndex = 3,
            ),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `skipping flow still exits when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel(segmentStepCounts = listOf(4, 1))

        viewModel.onIntent(TutorialFlowIntent.SkipRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        assertEquals(TutorialFlowPhase.Exited, viewModel.uiState.value.phase)
        assertEquals(
            AppAnalyticsEvent.TutorialSkipped(
                flowKey = testFlow.key,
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
    fun `session updates are ignored while Exiting, Persisting, or Exited`() = runTest {
        val sampleKey = TutorialSessionKey<String>(name = "selected_theme")
        val gate = CompletableDeferred<Unit>()
        tutorialRepository.markCompletedGate = gate
        val viewModel = createViewModel(segmentStepCounts = listOf(1))

        viewModel.onIntent(TutorialFlowIntent.SkipRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.UpdateSessionValue(key = sampleKey, value = "dark"))
        assertNull(viewModel.uiState.value.session[sampleKey])

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))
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

        assertEquals(TutorialCursor(segmentIndex = 0, stepIndex = 0), viewModel.uiState.value.activeCursor)
        assertEquals(5, viewModel.uiState.value.totalSteps)
        assertEquals(TutorialProgress(currentStep = 1, totalSteps = 5), viewModel.uiState.value.progress)

        repeat(3) {
            viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        }
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        val afterForward = viewModel.uiState.value
        assertEquals(TutorialCursor(segmentIndex = 2, stepIndex = 0), afterForward.activeCursor)
        assertEquals(4, afterForward.currentGlobalStep)
        assertFalse(afterForward.isFinalStep)

        viewModel.onIntent(TutorialFlowIntent.PreviousRequested(segmentIndex = 2))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 2))

        val afterBackward = viewModel.uiState.value
        assertEquals(TutorialCursor(segmentIndex = 0, stepIndex = 2), afterBackward.activeCursor)
        assertEquals(3, afterBackward.currentGlobalStep)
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
        assertEquals(TutorialCursor(segmentIndex = 1, stepIndex = 0), state.activeCursor)
        assertEquals(3, state.totalSteps)
        assertEquals(1, state.currentGlobalStep)
        assertFalse(state.canGoBack)
        assertFalse(state.hasPreviousEnabledSegment(1))
    }

    @Test
    fun `last disabled segment completes flow from previous enabled segment`() = runTest {
        val viewModel = createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(stepCount = 2),
                TutorialSegmentDescriptor(stepCount = 2, isEnabled = { false }),
            ),
        )
        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        assertTrue(viewModel.uiState.value.isFinalStep)
        assertTrue(viewModel.uiState.value.isLastEnabledSegment(0))

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))

        assertEquals(TutorialFlowPhase.Exited, viewModel.uiState.value.phase)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(
            AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
            analyticsTracker.lastLoggedEvent,
        )
    }

    @Test
    fun `UpdateSessionValue dynamically toggles future segment and updates canGoBack and isFinalStep live`() {
        val includeIntroKey = TutorialSessionKey(name = "include_intro", defaultValue = false)
        val includeBonusKey = TutorialSessionKey(name = "include_bonus", defaultValue = false)
        val viewModel = createViewModel(
            segments = listOf(
                TutorialSegmentDescriptor(
                    stepCount = 1,
                    isEnabled = { session -> session.getOrDefault(includeIntroKey, false) },
                ),
                TutorialSegmentDescriptor(stepCount = 1),
                TutorialSegmentDescriptor(
                    stepCount = 3,
                    isEnabled = { session -> session.getOrDefault(includeBonusKey, false) },
                ),
            ),
        )
        assertEquals(TutorialCursor(segmentIndex = 1, stepIndex = 0), viewModel.uiState.value.activeCursor)
        assertEquals(1, viewModel.uiState.value.totalSteps)
        assertFalse(viewModel.uiState.value.canGoBack)
        assertTrue(viewModel.uiState.value.isFinalStep)

        viewModel.onIntent(TutorialFlowIntent.UpdateSessionValue(key = includeIntroKey, value = true))
        viewModel.onIntent(TutorialFlowIntent.UpdateSessionValue(key = includeBonusKey, value = true))

        assertEquals(5, viewModel.uiState.value.totalSteps)
        assertTrue(viewModel.uiState.value.canGoBack)
        assertFalse(viewModel.uiState.value.isFinalStep)

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 1))
        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 1))

        val bonusState = viewModel.uiState.value
        assertEquals(TutorialCursor(segmentIndex = 2, stepIndex = 0), bonusState.activeCursor)
        assertEquals(3, bonusState.currentGlobalStep)
        assertEquals(TutorialProgress(currentStep = 3, totalSteps = 5), bonusState.progress)
    }

    @Test
    fun `isSegmentTransition remains true during intra-segment steps after cross-segment handoff`() {
        val viewModel = createViewModel(segmentStepCounts = listOf(1, 2))
        assertFalse(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 0))
        assertFalse(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = 0))
        assertTrue(viewModel.uiState.value.isSegmentTransition)

        viewModel.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = 1))
        assertTrue(viewModel.uiState.value.isSegmentTransition)
    }
}
