package com.example.upk.core.ui.tutorial

/** Default settle delay before revealing [TutorialOverlay] on initial entry from a production screen. */
const val DEFAULT_TUTORIAL_SETTLE_DELAY_MS: Long = 80L

/** Settle delay used when handing off directly from another segment within the same tutorial flow. */
const val SEGMENT_HANDOFF_SETTLE_DELAY_MS: Long = 0L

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
