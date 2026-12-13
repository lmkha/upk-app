package com.example.upk.core.ui.tutorial.component

import com.example.upk.core.ui.tutorial.model.TutorialTooltipPlacement
import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialTooltipPositionerTest {

    // ---------- Auto placement ----------

    @Test
    fun `auto places tooltip below target when space below is sufficient`() {
        val topPx = computeTooltipTopPx(
            overlayHeightPx = 2000,
            topInsetPx = 100,
            bottomInsetPx = 80,
            tooltipHeightPx = 300,
            spacingPx = 32,
            targetTopPx = 400,
            targetBottomPx = 500,
            placement = TutorialTooltipPlacement.Auto,
        )

        assertEquals(532, topPx)
    }

    @Test
    fun `auto flips tooltip above target when space below is smaller than tooltip and spacing`() {
        val topPx = computeTooltipTopPx(
            overlayHeightPx = 1000,
            topInsetPx = 50,
            bottomInsetPx = 50,
            tooltipHeightPx = 300,
            spacingPx = 32,
            targetTopPx = 700,
            targetBottomPx = 780,
            placement = TutorialTooltipPlacement.Auto,
        )

        // targetTopPx (700) - tooltipHeightPx (300) - spacingPx (32) = 368
        assertEquals(368, topPx)
    }

    // ---------- Explicit placement & safe clamping ----------

    @Test
    fun `explicit Above and Below override auto heuristic and clamp to safe drawing bounds`() {
        val forcedAboveClamped = computeTooltipTopPx(
            overlayHeightPx = 1000,
            topInsetPx = 100,
            bottomInsetPx = 50,
            tooltipHeightPx = 300,
            spacingPx = 32,
            targetTopPx = 180,
            targetBottomPx = 260,
            placement = TutorialTooltipPlacement.Above,
        )
        // minTopPx = 100 + 32 = 132
        assertEquals(132, forcedAboveClamped)

        val forcedBelowClamped = computeTooltipTopPx(
            overlayHeightPx = 1000,
            topInsetPx = 50,
            bottomInsetPx = 100,
            tooltipHeightPx = 300,
            spacingPx = 32,
            targetTopPx = 750,
            targetBottomPx = 820,
            placement = TutorialTooltipPlacement.Below,
        )
        // maxTopPx = 1000 - 100 - 300 - 32 = 568
        assertEquals(568, forcedBelowClamped)
    }

    @Test
    fun `small viewport clamps safely to minTopPx without throwing`() {
        val topPx = computeTooltipTopPx(
            overlayHeightPx = 200,
            topInsetPx = 80,
            bottomInsetPx = 80,
            tooltipHeightPx = 400,
            spacingPx = 24,
            targetTopPx = 100,
            targetBottomPx = 150,
            placement = TutorialTooltipPlacement.Auto,
        )

        assertEquals(104, topPx)
    }
}
