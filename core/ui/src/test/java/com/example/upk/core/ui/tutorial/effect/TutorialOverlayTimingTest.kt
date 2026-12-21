package com.example.upk.core.ui.tutorial.effect

import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialOverlayTimingTest {

    // ---------- Settle delay resolution ----------

    @Test
    fun `initial entry uses default settle delay`() {
        val settleDelayMs = resolveTutorialSettleDelayMs(isSegmentTransition = false)

        assertEquals(DEFAULT_TUTORIAL_SETTLE_DELAY_MS, settleDelayMs)
    }

    @Test
    fun `segment handoff uses handoff settle delay`() {
        val settleDelayMs = resolveTutorialSettleDelayMs(isSegmentTransition = true)

        assertEquals(SEGMENT_HANDOFF_SETTLE_DELAY_MS, settleDelayMs)
    }

    // ---------- Remaining duration calculation ----------

    @Test
    fun `resolveRemainingRevealDurationMs scales proportionally to remaining distance`() {
        assertEquals(260, resolveRemainingRevealDurationMs(1f, 0f, 260))
        assertEquals(130, resolveRemainingRevealDurationMs(0.5f, 0f, 260))
        assertEquals(180, resolveRemainingRevealDurationMs(0.5f, 1f, 360))
        assertEquals(1, resolveRemainingRevealDurationMs(0.999f, 1f, 260))
        assertEquals(0, resolveRemainingRevealDurationMs(1f, 1f, 260))
        assertEquals(0, resolveRemainingRevealDurationMs(0f, 1f, 0))
    }

    // ---------- Motion spec presets & validation ----------

    @Test
    fun `default motion spec matches expected overlay timing constants`() {
        val defaultSpec = TutorialMotionSpec.Default

        assertEquals(DEFAULT_TUTORIAL_SETTLE_DELAY_MS, defaultSpec.settleDelayMs)
        assertEquals(SEGMENT_HANDOFF_SETTLE_DELAY_MS, defaultSpec.segmentHandoffSettleDelayMs)
        assertEquals(DEFAULT_TUTORIAL_REVEAL_DURATION_MS, defaultSpec.enterDurationMs)
        assertEquals(DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS, defaultSpec.exitDurationMs)
        assertEquals(DEFAULT_TUTORIAL_STEP_RECT_DURATION_MS, defaultSpec.stepRectDurationMs)
        assertEquals(DEFAULT_TUTORIAL_STEP_CORNER_DURATION_MS, defaultSpec.stepCornerDurationMs)
        assertEquals(DEFAULT_TUTORIAL_TOOLTIP_MOVE_DURATION_MS, defaultSpec.tooltipMoveDurationMs)
    }

    @Test
    fun `instant motion spec zeroes all delays and durations`() {
        val instant = TutorialMotionSpec.Instant

        assertEquals(0L, instant.settleDelayMs)
        assertEquals(0L, instant.segmentHandoffSettleDelayMs)
        assertEquals(0, instant.enterDurationMs)
        assertEquals(0, instant.exitDurationMs)
        assertEquals(0, instant.stepRectDurationMs)
        assertEquals(0, instant.stepCornerDurationMs)
        assertEquals(0, instant.tooltipMoveDurationMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative enter duration throws IllegalArgumentException`() {
        TutorialMotionSpec(enterDurationMs = -1)
    }

    // ---------- Transition snap policy ----------

    @Test
    fun `snaps on initial placement regardless of reveal progress or duration`() {
        val shouldSnap = shouldSnapOverlayTransition(
            isInitialPlacement = true,
            revealProgress = 1f,
            durationMs = 300,
        )

        assertTrue(shouldSnap)
    }

    @Test
    fun `snaps when overlay is not yet revealed or duration is non-positive`() {
        assertTrue(
            shouldSnapOverlayTransition(
                isInitialPlacement = false,
                revealProgress = 0f,
                durationMs = 300,
            ),
        )
        assertTrue(
            shouldSnapOverlayTransition(
                isInitialPlacement = false,
                revealProgress = 1f,
                durationMs = 0,
            ),
        )
    }

    @Test
    fun `animates between steps once revealed with positive duration`() {
        val shouldSnap = shouldSnapOverlayTransition(
            isInitialPlacement = false,
            revealProgress = 1f,
            durationMs = 300,
        )

        assertFalse(shouldSnap)
    }
}
