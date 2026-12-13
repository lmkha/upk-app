package com.example.upk.core.ui.tutorial.effect

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class TutorialScrimEffectTest {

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

    // ---------- CornerIris geometry ----------

    @Test
    fun `corner iris at revealProgress 0 covers all 4 corners in cutout`() {
        val cutout = computeCornerIrisCutout(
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
    fun `corner iris at revealProgress 0_25 covers all 4 corners with scrim while center remains clear`() {
        val cutout = computeCornerIrisCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0.25f,
        )

        assertFalse(isInsideRoundedCutout(0f, 0f, cutout))
        assertFalse(isInsideRoundedCutout(canvasWidth, 0f, cutout))
        assertFalse(isInsideRoundedCutout(0f, canvasHeight, cutout))
        assertFalse(isInsideRoundedCutout(canvasWidth, canvasHeight, cutout))
        assertTrue(isInsideRoundedCutout(canvasWidth / 2f, canvasHeight / 2f, cutout))
    }

    @Test
    fun `corner iris at revealProgress 1 matches padded target rect and corner radius`() {
        val cutout = computeCornerIrisCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1f,
        )

        assertEquals(targetRect, cutout.rect)
        assertEquals(targetCornerRadiusPx, cutout.cornerRadiusPx, 1e-4f)
    }

    @Test
    fun `corner iris with zero canvas size falls back to padded target rect`() {
        val cutout = computeCornerIrisCutout(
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
    fun `corner iris clamps out of range revealProgress to 0 and 1`() {
        val belowZero = computeCornerIrisCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = -0.5f,
        )
        val atZero = computeCornerIrisCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0f,
        )
        val aboveOne = computeCornerIrisCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1.5f,
        )
        val atOne = computeCornerIrisCutout(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1f,
        )

        assertEquals(atZero, belowZero)
        assertEquals(atOne, aboveOne)
    }

    // ---------- ExpandFromTarget geometry ----------

    @Test
    fun `expand from target starts at zero size on target center and reaches full target at 1`() {
        val atZero = computeExpandFromTargetCutout(
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0f,
        )
        assertEquals(targetRect.center.x, atZero.rect.left, 1e-4f)
        assertEquals(targetRect.center.y, atZero.rect.top, 1e-4f)
        assertEquals(0f, atZero.rect.width, 1e-4f)
        assertEquals(0f, atZero.rect.height, 1e-4f)
        assertEquals(0f, atZero.cornerRadiusPx, 1e-4f)

        val atHalf = computeExpandFromTargetCutout(
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 0.5f,
        )
        assertEquals(targetRect.width * 0.5f, atHalf.rect.width, 1e-4f)
        assertEquals(targetRect.height * 0.5f, atHalf.rect.height, 1e-4f)
        assertEquals(targetCornerRadiusPx * 0.5f, atHalf.cornerRadiusPx, 1e-4f)

        val atOne = computeExpandFromTargetCutout(
            paddedTargetRect = targetRect,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = 1f,
        )
        assertEquals(targetRect, atOne.rect)
        assertEquals(targetCornerRadiusPx, atOne.cornerRadiusPx, 1e-4f)
    }

    @Test
    fun `expand from target clamps out of range revealProgress`() {
        val belowZero = computeExpandFromTargetCutout(targetRect, targetCornerRadiusPx, -1f)
        val atZero = computeExpandFromTargetCutout(targetRect, targetCornerRadiusPx, 0f)
        val aboveOne = computeExpandFromTargetCutout(targetRect, targetCornerRadiusPx, 2f)
        val atOne = computeExpandFromTargetCutout(targetRect, targetCornerRadiusPx, 1f)

        assertEquals(atZero, belowZero)
        assertEquals(atOne, aboveOne)
    }

    // ---------- Fade alpha ----------

    @Test
    fun `resolveFadeScrimAlpha scales base alpha linearly and clamps revealProgress`() {
        val baseAlpha = 0.28f

        assertEquals(0f, resolveFadeScrimAlpha(baseAlpha, -0.5f), 1e-4f)
        assertEquals(0f, resolveFadeScrimAlpha(baseAlpha, 0f), 1e-4f)
        assertEquals(0.14f, resolveFadeScrimAlpha(baseAlpha, 0.5f), 1e-4f)
        assertEquals(baseAlpha, resolveFadeScrimAlpha(baseAlpha, 1f), 1e-4f)
        assertEquals(baseAlpha, resolveFadeScrimAlpha(baseAlpha, 1.5f), 1e-4f)
    }
}
