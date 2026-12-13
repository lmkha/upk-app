package com.example.upk.core.ui.tutorial.effect

import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialTooltipTransitionTest {

    // ---------- Staggered reveal alpha ----------

    @Test
    fun `resolveStaggeredRevealAlpha returns 0 until threshold and ramps linearly to 1`() {
        assertEquals(0f, resolveStaggeredRevealAlpha(-0.2f), 1e-4f)
        assertEquals(0f, resolveStaggeredRevealAlpha(0f), 1e-4f)
        assertEquals(0f, resolveStaggeredRevealAlpha(TOOLTIP_REVEAL_START_FRACTION), 1e-4f)

        val defaultMidpoint = (TOOLTIP_REVEAL_START_FRACTION + 1f) / 2f
        assertEquals(0.5f, resolveStaggeredRevealAlpha(defaultMidpoint), 1e-4f)

        assertEquals(0.5f, resolveStaggeredRevealAlpha(0.75f, startFraction = 0.5f), 1e-4f)
        assertEquals(1f, resolveStaggeredRevealAlpha(1f), 1e-4f)
        assertEquals(1f, resolveStaggeredRevealAlpha(1.5f), 1e-4f)
    }

    // ---------- Transition parameter validation ----------

    @Test(expected = IllegalArgumentException::class)
    fun `fade slide up rejects startFraction equal to 1`() {
        TutorialTooltipTransition.FadeSlideUp(startFraction = 1f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `fade only rejects negative startFraction`() {
        TutorialTooltipTransition.FadeOnly(startFraction = -0.1f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `scale pop rejects initialScale greater than 1`() {
        TutorialTooltipTransition.ScalePop(initialScale = 1.2f)
    }
}
