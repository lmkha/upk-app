package com.example.upk.core.ui.tutorial

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class SpotlightRevealGeometryTest {

    private val canvasWidth = 1000f
    private val canvasHeight = 2000f
    private val targetRect = Rect(left = 100f, top = 300f, right = 400f, bottom = 420f)
    private val targetCornerRadiusPx = 24f

    private fun isInsideRoundedCutout(x: Float, y: Float, cutout: SpotlightCutout): Boolean {
        val rect = cutout.rect
        if (x < rect.left || x > rect.right || y < rect.top || y > rect.bottom) {
            return false
        }
        val radius = cutout.cornerRadiusPx.coerceAtMost(minOf(rect.width, rect.height) / 2f)
        val innerLeft = rect.left + radius
        val innerRight = rect.right - radius
        val innerTop = rect.top + radius
        val innerBottom = rect.bottom - radius
        val dx = when {
            x < innerLeft -> innerLeft - x
            x > innerRight -> x - innerRight
            else -> 0f
        }
        val dy = when {
            y < innerTop -> innerTop - y
            y > innerBottom -> y - innerBottom
            else -> 0f
        }
        return hypot(dx, dy) <= radius + 1e-3f
    }

    // ---------- Cutout interpolation ----------

    @Test
    fun `at revealProgress 0 cutout is centered on canvas and covers all 4 screen corners`() {
        val cutout = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0f,
        )

        val expectedRadius = hypot(canvasWidth / 2f, canvasHeight / 2f) + 1f
        assertEquals(expectedRadius, cutout.cornerRadiusPx, 1e-3f)
        assertEquals(canvasWidth / 2f, cutout.rect.center.x, 1e-3f)
        assertEquals(canvasHeight / 2f, cutout.rect.center.y, 1e-3f)
        assertTrue(isInsideRoundedCutout(0f, 0f, cutout))
        assertTrue(isInsideRoundedCutout(canvasWidth, 0f, cutout))
        assertTrue(isInsideRoundedCutout(0f, canvasHeight, cutout))
        assertTrue(isInsideRoundedCutout(canvasWidth, canvasHeight, cutout))
    }

    @Test
    fun `at revealProgress 0_25 all 4 corners are covered by scrim while center remains clear`() {
        val cutout = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0.25f,
        )

        assertTrue(!isInsideRoundedCutout(0f, 0f, cutout))
        assertTrue(!isInsideRoundedCutout(canvasWidth, 0f, cutout))
        assertTrue(!isInsideRoundedCutout(0f, canvasHeight, cutout))
        assertTrue(!isInsideRoundedCutout(canvasWidth, canvasHeight, cutout))
        assertTrue(isInsideRoundedCutout(canvasWidth / 2f, canvasHeight / 2f, cutout))
    }

    @Test
    fun `at revealProgress 1 cutout matches padded target rect and corner radius exactly`() {
        val cutout = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1f,
        )

        assertEquals(targetRect, cutout.rect)
        assertEquals(targetCornerRadiusPx, cutout.cornerRadiusPx, 1e-4f)
    }

    // ---------- Edge cases & clamping ----------

    @Test
    fun `zero canvas size falls back to padded target rect`() {
        val cutout = computeSpotlightCutout(
            canvasWidth = 0f,
            canvasHeight = 0f,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0f,
        )

        assertEquals(targetRect, cutout.rect)
        assertEquals(targetCornerRadiusPx, cutout.cornerRadiusPx, 1e-4f)
    }

    @Test
    fun `out of range revealProgress values are clamped to 0 and 1`() {
        val belowZero = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = -0.5f,
        )
        val atZero = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0f,
        )
        val aboveOne = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1.5f,
        )
        val atOne = computeSpotlightCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1f,
        )

        assertEquals(atZero, belowZero)
        assertEquals(atOne, aboveOne)
    }
}
