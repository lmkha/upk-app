package com.example.upk.core.ui.tutorial.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialBackBehaviorTest {

    // ---------- Back action resolution ----------

    @Test
    fun `STEP_BACK_OR_DISMISS invokes onPreviousClick when available`() {
        var previousCount = 0
        var dismissCount = 0

        val action = resolveTutorialBackAction(
            behavior = TutorialBackBehavior.STEP_BACK_OR_DISMISS,
            onPreviousClick = { previousCount++ },
            onDismissClick = { dismissCount++ },
        )
        action()

        assertEquals(1, previousCount)
        assertEquals(0, dismissCount)
    }

    @Test
    fun `STEP_BACK_OR_DISMISS falls back to onDismissClick when onPreviousClick is null`() {
        var dismissCount = 0

        val action = resolveTutorialBackAction(
            behavior = TutorialBackBehavior.STEP_BACK_OR_DISMISS,
            onPreviousClick = null,
            onDismissClick = { dismissCount++ },
        )
        action()

        assertEquals(1, dismissCount)
    }

    @Test
    fun `ALWAYS_DISMISS invokes onDismissClick even when onPreviousClick is available`() {
        var previousCount = 0
        var dismissCount = 0

        val action = resolveTutorialBackAction(
            behavior = TutorialBackBehavior.ALWAYS_DISMISS,
            onPreviousClick = { previousCount++ },
            onDismissClick = { dismissCount++ },
        )
        action()

        assertEquals(0, previousCount)
        assertEquals(1, dismissCount)
    }

    @Test
    fun `ALWAYS_DISMISS invokes onDismissClick when onPreviousClick is null`() {
        var dismissCount = 0

        val action = resolveTutorialBackAction(
            behavior = TutorialBackBehavior.ALWAYS_DISMISS,
            onPreviousClick = null,
            onDismissClick = { dismissCount++ },
        )
        action()

        assertEquals(1, dismissCount)
    }
}
