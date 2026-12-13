package com.example.upk.tutorial.data.repository

import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.tutorial.domain.models.TutorialCursor
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowPhase
import com.example.upk.tutorial.domain.models.TutorialPendingTransition
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TutorialFlowSessionManagerImplTest {

    private val testFlow = TutorialFlow(key = "test_flow", version = 1)
    private val segment0 = TutorialSegmentId("segment_0")
    private val segment1 = TutorialSegmentId("segment_1")
    private val segment2 = TutorialSegmentId("segment_2")

    private lateinit var tutorialRepository: FakeTutorialRepository
    private lateinit var analyticsTracker: FakeAnalyticsTracker

    @Before
    fun setUp() {
        tutorialRepository = FakeTutorialRepository()
        analyticsTracker = FakeAnalyticsTracker()
    }

    private fun createManager(
        scope: CoroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
    ): TutorialFlowSessionManagerImpl = TutorialFlowSessionManagerImpl(
        completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        analyticsTracker = analyticsTracker,
        applicationScope = scope,
    )

    private fun descriptorsFor(stepCounts: List<Int>): List<TutorialSegmentDescriptor> =
        stepCounts.mapIndexed { index, stepCount ->
            TutorialSegmentDescriptor(
                id = TutorialSegmentId("segment_$index"),
                stepCount = stepCount,
            )
        }

    // ---------- Lifecycle: Idle, start, clear, sessionId isolation ----------

    @Test
    fun `initial state starts Idle with sessionId 0`() {
        val manager = createManager()

        val state = manager.state.value

        assertEquals(0L, state.sessionId)
        assertEquals(TutorialFlowPhase.Idle, state.phase)
        assertNull(state.activeCursor)
        assertEquals(TutorialSegmentSnapshot(), state.snapshotFor(segment0))
    }

    @Test
    fun `start sets Active cursor at first enabled segment and returns monotonic sessionIds`() {
        val manager = createManager()

        val firstSessionId = manager.start(testFlow, descriptorsFor(listOf(4, 1)))
        val firstState = manager.state.value

        assertEquals(1L, firstSessionId)
        assertEquals(
            TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
            firstState.phase,
        )
        assertEquals(0, firstState.activeStepIndexFor(0))
        assertNull(firstState.activeStepIndexFor(1))
        assertEquals(5, firstState.totalSteps)
        assertEquals(1, firstState.currentGlobalStep)
        assertFalse(firstState.canGoBack)
        assertFalse(firstState.isFinalStep)
        assertFalse(firstState.isSegmentTransition)

        val secondSessionId = manager.start(testFlow, descriptorsFor(listOf(2)))
        assertEquals(2L, secondSessionId)
        assertEquals(2, manager.state.value.totalSteps)
    }

    @Test
    fun `clear resets state to Idle for matching sessionId and ignores stale sessionId`() {
        val manager = createManager()
        val firstSessionId = manager.start(testFlow, descriptorsFor(listOf(4, 1)))
        val secondSessionId = manager.start(testFlow, descriptorsFor(listOf(2)))

        manager.clear(firstSessionId)
        assertEquals(secondSessionId, manager.state.value.sessionId)
        assertTrue(manager.state.value.phase is TutorialFlowPhase.Active)

        manager.clear(secondSessionId)
        assertEquals(0L, manager.state.value.sessionId)
        assertEquals(TutorialFlowPhase.Idle, manager.state.value.phase)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `start with empty segments throws IllegalArgumentException`() {
        createManager().start(testFlow, emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `start with duplicate TutorialSegmentId throws IllegalArgumentException`() {
        createManager().start(
            testFlow,
            listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 2),
                TutorialSegmentDescriptor(id = segment0, stepCount = 1),
            ),
        )
    }

    // ---------- Segment projection & observation ----------

    @Test
    fun `observeSegment projects active slice only for matching segment and hides inactive segments`() =
        runTest(UnconfinedTestDispatcher()) {
            val manager = createManager(scope = backgroundScope)
            manager.start(testFlow, descriptorsFor(listOf(2, 1)))

            val seg0Snapshots = mutableListOf<TutorialSegmentSnapshot>()
            val seg1Snapshots = mutableListOf<TutorialSegmentSnapshot>()
            val job0 = launch { manager.observeSegment(segment0).collect(seg0Snapshots::add) }
            val job1 = launch { manager.observeSegment(segment1).collect(seg1Snapshots::add) }

            assertEquals(
                TutorialSegmentSnapshot(
                    activeStepIndex = 0,
                    currentGlobalStep = 1,
                    totalSteps = 3,
                    canGoBack = false,
                    isFinalStep = false,
                ),
                seg0Snapshots.last(),
            )
            assertEquals(
                TutorialSegmentSnapshot(
                    activeStepIndex = null,
                    currentGlobalStep = 1,
                    totalSteps = 3,
                    canGoBack = false,
                    isFinalStep = false,
                ),
                seg1Snapshots.last(),
            )

            manager.next(segment0)
            manager.next(segment0)
            assertNull(seg0Snapshots.last().activeStepIndex)

            manager.onExitAnimationFinished(segment0)
            assertEquals(
                TutorialSegmentSnapshot(
                    activeStepIndex = 0,
                    currentGlobalStep = 3,
                    totalSteps = 3,
                    canGoBack = true,
                    isFinalStep = true,
                ),
                seg1Snapshots.last(),
            )

            assertEquals(TutorialSegmentSnapshot(), manager.observeSegment(segment2).first())

            job0.cancel()
            job1.cancel()
        }

    // ---------- Intra-segment & cross-segment progression ----------

    @Test
    fun `next within segment advances cursor stepIndex and enables canGoBack`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(4, 1)))

        manager.next(segment0)
        manager.next(segment0)

        val state = manager.state.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 2)), state.phase)
        assertEquals(2, state.activeStepIndexFor(0))
        assertEquals(3, state.currentGlobalStep)
        assertTrue(state.canGoBack)
        assertFalse(state.isFinalStep)
        assertFalse(state.isSegmentTransition)
    }

    @Test
    fun `next and previous for inactive or unknown segment are ignored`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(4, 1)))

        manager.next(segment1)
        manager.previous(segment1)
        manager.next(segment2)

        val state = manager.state.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)), state.phase)
        assertEquals(1, state.currentGlobalStep)
    }

    @Test
    fun `next on final local step of non-final segment enters Exiting until onExitAnimationFinished`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(4, 1)))
        repeat(3) { manager.next(segment0) }
        assertFalse(manager.state.value.isFinalStep)

        manager.next(segment0)

        val exitingState = manager.state.value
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

        manager.onExitAnimationFinished(segment0)

        val nextState = manager.state.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 1, stepIndex = 0)), nextState.phase)
        assertEquals(0, nextState.activeStepIndexFor(1))
        assertEquals(5, nextState.currentGlobalStep)
        assertTrue(nextState.isFinalStep)
        assertTrue(nextState.canGoBack)
        assertTrue(nextState.isSegmentTransition)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    // ---------- Backward navigation ----------

    @Test
    fun `previous within segment decrements stepIndex`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(4, 1)))
        manager.next(segment0)
        manager.next(segment0)

        manager.previous(segment0)

        val state = manager.state.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 1)), state.phase)
        assertEquals(2, state.currentGlobalStep)
        assertTrue(state.canGoBack)
    }

    @Test
    fun `previous on step 0 returns to previous segment last step after onExitAnimationFinished`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(4, 2)))
        repeat(4) { manager.next(segment0) }
        manager.onExitAnimationFinished(segment0)

        manager.previous(segment1)

        val exitingState = manager.state.value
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

        manager.onExitAnimationFinished(segment1)

        val state = manager.state.value
        assertEquals(TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 3)), state.phase)
        assertEquals(4, state.currentGlobalStep)
        assertTrue(state.isSegmentTransition)
        assertFalse(state.isFinalStep)
    }

    @Test
    fun `previous on first enabled segment step 0 is ignored`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(4, 1)))

        manager.previous(segment0)

        assertEquals(
            TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
            manager.state.value.phase,
        )
    }

    @Test
    fun `onExitAnimationFinished for mismatched segment is ignored`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(1, 1)))
        manager.next(segment0)

        manager.onExitAnimationFinished(segment1)

        assertTrue(manager.state.value.phase is TutorialFlowPhase.Exiting)
    }

    // ---------- Completion & skip persistence ----------

    @Test
    fun `completing final segment awaits persistence after onExitAnimationFinished and logs TutorialCompleted`() =
        runTest(UnconfinedTestDispatcher()) {
            val gate = CompletableDeferred<Unit>()
            tutorialRepository.markCompletedGate = gate
            val manager = createManager(scope = backgroundScope)
            manager.start(testFlow, descriptorsFor(listOf(1, 1)))
            manager.next(segment0)
            manager.onExitAnimationFinished(segment0)
            assertTrue(manager.state.value.isFinalStep)

            manager.next(segment1)
            assertEquals(
                TutorialFlowPhase.Exiting(
                    fromSegmentIndex = 1,
                    fromStepIndex = 0,
                    pending = TutorialPendingTransition.CompleteFlow,
                ),
                manager.state.value.phase,
            )
            assertEquals(0, tutorialRepository.markCompletedCallCount)

            manager.onExitAnimationFinished(segment1)

            assertEquals(TutorialFlowPhase.Persisting, manager.state.value.phase)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertEquals(0, analyticsTracker.logEventCallCount)

            gate.complete(Unit)

            assertEquals(TutorialFlowPhase.Exited, manager.state.value.phase)
            assertEquals(testFlow.key, tutorialRepository.lastMarkedFlowKey)
            assertEquals(testFlow.version, tutorialRepository.lastMarkedVersion)
            assertEquals(1, analyticsTracker.logEventCallCount)
            assertEquals(
                AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
                analyticsTracker.lastLoggedEvent,
            )
        }

    @Test
    fun `clearing during Persisting prevents delayed completion from mutating Idle or new session`() =
        runTest(UnconfinedTestDispatcher()) {
            val gate = CompletableDeferred<Unit>()
            tutorialRepository.markCompletedGate = gate
            val manager = createManager(scope = backgroundScope)
            val firstSessionId = manager.start(testFlow, descriptorsFor(listOf(1)))
            manager.next(segment0)
            manager.onExitAnimationFinished(segment0)
            assertEquals(TutorialFlowPhase.Persisting, manager.state.value.phase)

            manager.clear(firstSessionId)
            assertEquals(TutorialFlowPhase.Idle, manager.state.value.phase)

            val secondSessionId = manager.start(testFlow, descriptorsFor(listOf(2)))
            gate.complete(Unit)

            assertEquals(secondSessionId, manager.state.value.sessionId)
            assertEquals(
                TutorialFlowPhase.Active(TutorialCursor(segmentIndex = 0, stepIndex = 0)),
                manager.state.value.phase,
            )
        }

    @Test
    fun `duplicate actions while Exiting or Persisting are ignored`() =
        runTest(UnconfinedTestDispatcher()) {
            val gate = CompletableDeferred<Unit>()
            tutorialRepository.markCompletedGate = gate
            val manager = createManager(scope = backgroundScope)
            manager.start(testFlow, descriptorsFor(listOf(1)))

            manager.next(segment0)
            manager.next(segment0)
            manager.skip(segment0)
            manager.onExitAnimationFinished(segment0)
            manager.onExitAnimationFinished(segment0)

            assertEquals(TutorialFlowPhase.Persisting, manager.state.value.phase)
            assertEquals(1, tutorialRepository.markCompletedCallCount)

            gate.complete(Unit)

            assertEquals(TutorialFlowPhase.Exited, manager.state.value.phase)
            assertEquals(1, analyticsTracker.logEventCallCount)
        }

    @Test
    fun `completing final segment still exits when persistence fails`() =
        runTest(UnconfinedTestDispatcher()) {
            tutorialRepository.markCompletedError = RuntimeException("Disk full")
            val manager = createManager(scope = backgroundScope)
            manager.start(testFlow, descriptorsFor(listOf(1)))

            manager.next(segment0)
            manager.onExitAnimationFinished(segment0)

            assertEquals(TutorialFlowPhase.Exited, manager.state.value.phase)
            assertEquals(
                AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
                analyticsTracker.lastLoggedEvent,
            )
        }

    @Test
    fun `skipping flow captures global step during Exiting, awaits persistence, and logs TutorialSkipped`() =
        runTest(UnconfinedTestDispatcher()) {
            val gate = CompletableDeferred<Unit>()
            tutorialRepository.markCompletedGate = gate
            val manager = createManager(scope = backgroundScope)
            manager.start(testFlow, descriptorsFor(listOf(4, 1)))
            manager.next(segment0)
            manager.next(segment0)

            manager.skip(segment0)
            assertEquals(
                TutorialFlowPhase.Exiting(
                    fromSegmentIndex = 0,
                    fromStepIndex = 2,
                    pending = TutorialPendingTransition.SkipFlow(globalStepAtSkip = 3),
                ),
                manager.state.value.phase,
            )
            assertEquals(0, tutorialRepository.markCompletedCallCount)

            manager.onExitAnimationFinished(segment0)

            assertEquals(TutorialFlowPhase.Persisting, manager.state.value.phase)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertNull(analyticsTracker.lastLoggedEvent)

            gate.complete(Unit)

            assertEquals(TutorialFlowPhase.Exited, manager.state.value.phase)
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
    fun `skipping flow still exits when persistence fails`() =
        runTest(UnconfinedTestDispatcher()) {
            tutorialRepository.markCompletedError = RuntimeException("Disk full")
            val manager = createManager(scope = backgroundScope)
            manager.start(testFlow, descriptorsFor(listOf(4, 1)))

            manager.skip(segment0)
            manager.onExitAnimationFinished(segment0)

            assertEquals(TutorialFlowPhase.Exited, manager.state.value.phase)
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
    fun `updateSession stores value in session and clearSession removes it`() {
        val sampleKey = TutorialSessionKey(name = "selected_theme", defaultValue = "system")
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(1)))

        manager.updateSession(key = sampleKey, value = "dark")
        assertEquals("dark", manager.state.value.session[sampleKey])
        assertTrue(sampleKey in manager.state.value.session)

        manager.clearSession(key = sampleKey)
        assertEquals("system", manager.state.value.session[sampleKey])
        assertFalse(sampleKey in manager.state.value.session)
    }

    @Test
    fun `session updates are ignored while Idle, Exiting, Persisting, or Exited`() =
        runTest(UnconfinedTestDispatcher()) {
            val sampleKey = TutorialSessionKey<String>(name = "selected_theme")
            val gate = CompletableDeferred<Unit>()
            tutorialRepository.markCompletedGate = gate
            val manager = createManager(scope = backgroundScope)

            manager.updateSession(key = sampleKey, value = "idle")
            assertNull(manager.state.value.session[sampleKey])

            manager.start(testFlow, descriptorsFor(listOf(1)))
            manager.skip(segment0)
            manager.updateSession(key = sampleKey, value = "dark")
            assertNull(manager.state.value.session[sampleKey])

            manager.onExitAnimationFinished(segment0)
            manager.updateSession(key = sampleKey, value = "dark")
            assertNull(manager.state.value.session[sampleKey])

            gate.complete(Unit)
            manager.updateSession(key = sampleKey, value = "light")
            assertNull(manager.state.value.session[sampleKey])
        }

    // ---------- Conditional segments ----------

    @Test(expected = IllegalArgumentException::class)
    fun `all segments disabled throws IllegalArgumentException`() {
        createManager().start(
            testFlow,
            listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 2, isEnabled = { false }),
                TutorialSegmentDescriptor(id = segment1, stepCount = 1, isEnabled = { false }),
            ),
        )
    }

    @Test
    fun `middle disabled segment is skipped forward and backward and excluded from totalSteps`() {
        val manager = createManager()
        manager.start(
            testFlow,
            listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 3),
                TutorialSegmentDescriptor(id = segment1, stepCount = 4, isEnabled = { false }),
                TutorialSegmentDescriptor(id = segment2, stepCount = 2),
            ),
        )

        assertEquals(TutorialCursor(segmentIndex = 0, stepIndex = 0), manager.state.value.activeCursor)
        assertEquals(5, manager.state.value.totalSteps)

        repeat(3) { manager.next(segment0) }
        manager.onExitAnimationFinished(segment0)

        val afterForward = manager.state.value
        assertEquals(TutorialCursor(segmentIndex = 2, stepIndex = 0), afterForward.activeCursor)
        assertEquals(4, afterForward.currentGlobalStep)
        assertFalse(afterForward.isFinalStep)

        manager.previous(segment2)
        manager.onExitAnimationFinished(segment2)

        val afterBackward = manager.state.value
        assertEquals(TutorialCursor(segmentIndex = 0, stepIndex = 2), afterBackward.activeCursor)
        assertEquals(3, afterBackward.currentGlobalStep)
    }

    @Test
    fun `first disabled segment initializes at first enabled segment with canGoBack false`() {
        val manager = createManager()
        manager.start(
            testFlow,
            listOf(
                TutorialSegmentDescriptor(id = segment0, stepCount = 4, isEnabled = { false }),
                TutorialSegmentDescriptor(id = segment1, stepCount = 2),
                TutorialSegmentDescriptor(id = segment2, stepCount = 1),
            ),
        )

        val state = manager.state.value
        assertEquals(TutorialCursor(segmentIndex = 1, stepIndex = 0), state.activeCursor)
        assertEquals(3, state.totalSteps)
        assertEquals(1, state.currentGlobalStep)
        assertFalse(state.canGoBack)
        assertFalse(state.hasPreviousEnabledSegment(1))
    }

    @Test
    fun `last disabled segment completes flow from previous enabled segment`() =
        runTest(UnconfinedTestDispatcher()) {
            val manager = createManager(scope = backgroundScope)
            manager.start(
                testFlow,
                listOf(
                    TutorialSegmentDescriptor(id = segment0, stepCount = 2),
                    TutorialSegmentDescriptor(id = segment1, stepCount = 2, isEnabled = { false }),
                ),
            )
            manager.next(segment0)
            assertTrue(manager.state.value.isFinalStep)
            assertTrue(manager.state.value.isLastEnabledSegment(0))

            manager.next(segment0)
            manager.onExitAnimationFinished(segment0)

            assertEquals(TutorialFlowPhase.Exited, manager.state.value.phase)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertEquals(
                AppAnalyticsEvent.TutorialCompleted(flowKey = testFlow.key),
                analyticsTracker.lastLoggedEvent,
            )
        }

    @Test
    fun `updateSession dynamically toggles future segment and updates canGoBack and isFinalStep live`() {
        val includeIntroKey = TutorialSessionKey(name = "include_intro", defaultValue = false)
        val includeBonusKey = TutorialSessionKey(name = "include_bonus", defaultValue = false)
        val manager = createManager()
        manager.start(
            testFlow,
            listOf(
                TutorialSegmentDescriptor(
                    id = segment0,
                    stepCount = 1,
                    isEnabled = { session -> session.getOrDefault(includeIntroKey, false) },
                ),
                TutorialSegmentDescriptor(id = segment1, stepCount = 1),
                TutorialSegmentDescriptor(
                    id = segment2,
                    stepCount = 3,
                    isEnabled = { session -> session.getOrDefault(includeBonusKey, false) },
                ),
            ),
        )
        assertEquals(TutorialCursor(segmentIndex = 1, stepIndex = 0), manager.state.value.activeCursor)
        assertEquals(1, manager.state.value.totalSteps)
        assertFalse(manager.state.value.canGoBack)
        assertTrue(manager.state.value.isFinalStep)

        manager.updateSession(key = includeIntroKey, value = true)
        manager.updateSession(key = includeBonusKey, value = true)

        assertEquals(5, manager.state.value.totalSteps)
        assertTrue(manager.state.value.canGoBack)
        assertFalse(manager.state.value.isFinalStep)

        manager.next(segment1)
        manager.onExitAnimationFinished(segment1)

        val bonusState = manager.state.value
        assertEquals(TutorialCursor(segmentIndex = 2, stepIndex = 0), bonusState.activeCursor)
        assertEquals(3, bonusState.currentGlobalStep)
        assertEquals(5, bonusState.totalSteps)
    }

    @Test
    fun `isSegmentTransition remains true during intra-segment steps after cross-segment handoff`() {
        val manager = createManager()
        manager.start(testFlow, descriptorsFor(listOf(1, 2)))
        assertFalse(manager.state.value.isSegmentTransition)

        manager.next(segment0)
        assertFalse(manager.state.value.isSegmentTransition)

        manager.onExitAnimationFinished(segment0)
        assertTrue(manager.state.value.isSegmentTransition)

        manager.next(segment1)
        assertTrue(manager.state.value.isSegmentTransition)
    }
}
