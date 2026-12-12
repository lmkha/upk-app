package com.example.upk.core.ui.tutorial

import org.junit.Assert.assertEquals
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

    // ---------- Initial reveal, exit duration & tooltip stagger ----------

    @Test
    fun `both initial entry and segment handoff animate reveal`() {
        assertTrue(resolveTutorialAnimateInitialReveal(isSegmentTransition = false))
        assertTrue(resolveTutorialAnimateInitialReveal(isSegmentTransition = true))
    }

    @Test
    fun `resolveRemainingRevealDurationMs scales proportionally to remaining distance`() {
        assertEquals(260, resolveRemainingRevealDurationMs(1f, 0f, 260))
        assertEquals(130, resolveRemainingRevealDurationMs(0.5f, 0f, 260))
        assertEquals(180, resolveRemainingRevealDurationMs(0.5f, 1f, 360))
        assertEquals(1, resolveRemainingRevealDurationMs(0.999f, 1f, 260))
        assertEquals(0, resolveRemainingRevealDurationMs(1f, 1f, 260))
        assertEquals(0, resolveRemainingRevealDurationMs(0f, 1f, 0))
    }

    @Test
    fun `resolveTooltipRevealAlpha stays hidden until threshold then ramps linearly to 1`() {
        assertEquals(0f, resolveTooltipRevealAlpha(-0.2f), 1e-4f)
        assertEquals(0f, resolveTooltipRevealAlpha(0f), 1e-4f)
        assertEquals(0f, resolveTooltipRevealAlpha(TOOLTIP_REVEAL_START_FRACTION), 1e-4f)

        val midpoint = (TOOLTIP_REVEAL_START_FRACTION + 1f) / 2f
        assertEquals(0.5f, resolveTooltipRevealAlpha(midpoint), 1e-4f)

        assertEquals(1f, resolveTooltipRevealAlpha(1f), 1e-4f)
        assertEquals(1f, resolveTooltipRevealAlpha(1.5f), 1e-4f)
    }
}
