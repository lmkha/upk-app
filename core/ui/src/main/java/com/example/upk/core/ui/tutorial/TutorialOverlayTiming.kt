package com.example.upk.core.ui.tutorial

import kotlin.math.abs

/** Default settle delay before revealing [TutorialOverlay] on initial entry from a production screen. */
const val DEFAULT_TUTORIAL_SETTLE_DELAY_MS: Long = 80L

/** Settle delay used when handing off directly from another segment within the same tutorial flow. */
const val SEGMENT_HANDOFF_SETTLE_DELAY_MS: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS

/** Default duration in milliseconds for the 4-corner iris-in reveal animation. */
const val DEFAULT_TUTORIAL_REVEAL_DURATION_MS: Int = 360

/** Default duration in milliseconds for the reverse iris-out exit animation. */
const val DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS: Int = 260

internal const val TOOLTIP_REVEAL_START_FRACTION: Float = 0.55f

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

/**
 * Resolves whether [TutorialOverlay] should play its initial 4-corner reveal animation.
 * Enabled for both initial entry and segment handoffs after the previous segment retreats cleanly.
 */
fun resolveTutorialAnimateInitialReveal(isSegmentTransition: Boolean): Boolean = true

internal fun resolveTooltipRevealAlpha(revealProgress: Float): Float = when {
    revealProgress >= 1f -> 1f
    revealProgress <= TOOLTIP_REVEAL_START_FRACTION -> 0f
    else -> (
        (revealProgress - TOOLTIP_REVEAL_START_FRACTION) /
            (1f - TOOLTIP_REVEAL_START_FRACTION)
        ).coerceIn(0f, 1f)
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
