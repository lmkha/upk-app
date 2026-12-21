package com.example.upk.core.ui.tutorial.effect

import com.example.upk.core.ui.tutorial.TutorialOverlay
import kotlin.math.abs

/** Default settle delay before revealing [TutorialOverlay] on initial entry from a production screen. */
const val DEFAULT_TUTORIAL_SETTLE_DELAY_MS: Long = 32L

/** Settle delay used when handing off directly from another segment within the same tutorial flow. */
const val SEGMENT_HANDOFF_SETTLE_DELAY_MS: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS

/** Default duration in milliseconds for the initial overlay reveal animation. */
const val DEFAULT_TUTORIAL_REVEAL_DURATION_MS: Int = 360

/** Default duration in milliseconds for the reverse overlay exit reveal animation. */
const val DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS: Int = 260

/** Default duration in milliseconds for spotlight bounds interpolation between steps. */
const val DEFAULT_TUTORIAL_STEP_RECT_DURATION_MS: Int = 300

/** Default duration in milliseconds for spotlight corner radius interpolation between steps. */
const val DEFAULT_TUTORIAL_STEP_CORNER_DURATION_MS: Int = 300

/** Default duration in milliseconds for tooltip vertical repositioning between steps. */
const val DEFAULT_TUTORIAL_TOOLTIP_MOVE_DURATION_MS: Int = 250

internal const val TOOLTIP_REVEAL_START_FRACTION: Float = 0.35f

/**
 * Resolves the overlay settle delay based on whether the screen is entered via an in-flow
 * segment handoff ([isSegmentTransition] = `true`) or initial flow entry (`false`).
 */
fun resolveTutorialSettleDelayMs(isSegmentTransition: Boolean): Long =
    if (isSegmentTransition) {
        SEGMENT_HANDOFF_SETTLE_DELAY_MS
    } else {
        DEFAULT_TUTORIAL_SETTLE_DELAY_MS
    }

internal fun resolveStaggeredRevealAlpha(
    revealProgress: Float,
    startFraction: Float = TOOLTIP_REVEAL_START_FRACTION,
): Float {
    val clampedStart = startFraction.coerceIn(0f, 0.9999f)
    return when {
        revealProgress >= 1f -> 1f
        revealProgress <= clampedStart -> 0f
        else -> (
            (revealProgress - clampedStart) /
                (1f - clampedStart)
            ).coerceIn(0f, 1f)
    }
}

internal fun resolveRemainingRevealDurationMs(
    currentProgress: Float,
    targetProgress: Float,
    fullDurationMs: Int,
): Int {
    if (fullDurationMs <= 0) return 0
    val distance = abs(targetProgress - currentProgress).coerceIn(0f, 1f)
    if (distance == 0f) return 0
    return (distance * fullDurationMs).toInt().coerceAtLeast(1)
}

internal fun shouldSnapOverlayTransition(
    isInitialPlacement: Boolean,
    revealProgress: Float,
    durationMs: Int,
): Boolean = isInitialPlacement || revealProgress <= 0f || durationMs <= 0
