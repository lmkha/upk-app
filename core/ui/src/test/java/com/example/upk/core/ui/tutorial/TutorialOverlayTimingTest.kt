package com.example.upk.core.ui.tutorial

import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialOverlayTimingTest {

    // ---------- Settle delay resolution ----------

    @Test
    fun `initial entry uses default settle delay`() {
        val settleDelayMs = resolveTutorialSettleDelayMs(isSegmentTransition = false)

        assertEquals(DEFAULT_TUTORIAL_SETTLE_DELAY_MS, settleDelayMs)
    }

    @Test
    fun `segment handoff uses zero settle delay`() {
        val settleDelayMs = resolveTutorialSettleDelayMs(isSegmentTransition = true)

        assertEquals(SEGMENT_HANDOFF_SETTLE_DELAY_MS, settleDelayMs)
    }
}
