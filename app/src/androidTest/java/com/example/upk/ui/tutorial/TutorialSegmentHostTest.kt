package com.example.upk.ui.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.tutorial.domain.models.TutorialCursor
import com.example.upk.tutorial.domain.models.TutorialFlowPhase
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialPendingTransition
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TutorialSegmentHostTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val segment0 = TutorialSegmentId("segment_0")
    private val segment1 = TutorialSegmentId("segment_1")

    private fun activeState(
        sessionId: Long = 1L,
        segmentIndex: Int = 0,
        stepIndex: Int = 0,
        isSegmentTransition: Boolean = false,
    ): TutorialFlowState = TutorialFlowState(
        sessionId = sessionId,
        phase = TutorialFlowPhase.Active(TutorialCursor(segmentIndex = segmentIndex, stepIndex = stepIndex)),
        segmentIds = listOf(segment0, segment1),
        segmentStepCounts = listOf(4, 1),
        enabledSegmentIndices = listOf(0, 1),
        isSegmentTransition = isSegmentTransition,
    )

    @Test
    fun staysOnCurrentSegmentWhileActiveCursorAndExitingOrPersisting() {
        val flowState = MutableStateFlow(activeState(segmentIndex = 0, stepIndex = 0))
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    flowState = flowState,
                    sessionId = 1L,
                    segmentIndex = 0,
                    segmentRoutes = listOf("segment_0", "segment_1"),
                    onNavigateToSegment = { navigatedRoutes.add(it) },
                    onExitFlow = { exitCallCount++ },
                ) {
                    Text("Hosted")
                }
            }
        }

        flowState.value = activeState(segmentIndex = 0, stepIndex = 1)
        composeRule.waitForIdle()
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(0, exitCallCount)

        flowState.value = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Exiting(
                fromSegmentIndex = 0,
                fromStepIndex = 3,
                pending = TutorialPendingTransition.MoveTo(
                    target = TutorialCursor(segmentIndex = 1, stepIndex = 0),
                ),
            ),
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )
        composeRule.waitForIdle()
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(0, exitCallCount)

        flowState.value = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Persisting,
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )
        composeRule.waitForIdle()
        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(0, exitCallCount)
    }

    @Test
    fun navigatesWhenActiveCursorMovesToDifferentSegmentAndExitsOnExited() {
        val flowState = MutableStateFlow(activeState(segmentIndex = 0, stepIndex = 0))
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    flowState = flowState,
                    sessionId = 1L,
                    segmentIndex = 0,
                    segmentRoutes = listOf("segment_0", "segment_1"),
                    onNavigateToSegment = { navigatedRoutes.add(it) },
                    onExitFlow = { exitCallCount++ },
                ) {
                    Text("Hosted")
                }
            }
        }

        flowState.value = activeState(segmentIndex = 1, stepIndex = 0, isSegmentTransition = true)
        composeRule.waitForIdle()

        assertEquals(listOf("segment_1"), navigatedRoutes)
        assertEquals(0, exitCallCount)

        flowState.value = TutorialFlowState(
            sessionId = 1L,
            phase = TutorialFlowPhase.Exited,
            segmentIds = listOf(segment0, segment1),
            segmentStepCounts = listOf(4, 1),
            enabledSegmentIndices = listOf(0, 1),
        )
        composeRule.waitForIdle()

        assertEquals(1, exitCallCount)
    }

    @Test
    fun ignoresNavigationAndExitWhenSessionIdDoesNotMatch() {
        val flowState = MutableStateFlow(activeState(sessionId = 2L, segmentIndex = 1))
        val navigatedRoutes = mutableListOf<String>()
        var exitCallCount = 0

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentHost(
                    flowState = flowState,
                    sessionId = 1L,
                    segmentIndex = 0,
                    segmentRoutes = listOf("segment_0", "segment_1"),
                    onNavigateToSegment = { navigatedRoutes.add(it) },
                    onExitFlow = { exitCallCount++ },
                ) {
                    Text("Hosted")
                }
            }
        }

        flowState.value = TutorialFlowState(
            sessionId = 2L,
            phase = TutorialFlowPhase.Exited,
        )
        composeRule.waitForIdle()

        assertTrue(navigatedRoutes.isEmpty())
        assertEquals(0, exitCallCount)
    }

    @Test
    fun providesInitialAndHandoffOverlayConfigThroughCompositionLocal() {
        val flowState = MutableStateFlow(activeState(segmentIndex = 0, isSegmentTransition = false))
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
                    flowState = flowState,
                    sessionId = 1L,
                    segmentIndex = 0,
                    segmentRoutes = listOf("segment_0", "segment_1"),
                    overlayConfig = providedConfig,
                    onNavigateToSegment = {},
                    onExitFlow = {},
                ) {
                    latestConfig = LocalTutorialOverlayConfig.current
                }
            }
        }

        composeRule.runOnIdle {
            assertEquals(80L, latestConfig?.motion?.settleDelayMs)
        }

        flowState.value = activeState(segmentIndex = 0, isSegmentTransition = true)
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(25L, latestConfig?.motion?.settleDelayMs)
        }
    }
}
