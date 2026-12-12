package com.example.upk.core.domain.tutorial

/**
 * Uniform exit outcomes emitted by a feature tutorial segment so a flow coordinator
 * can advance, step backward, or terminate the enclosing tutorial flow.
 */
enum class TutorialSegmentExit {
    COMPLETED,
    SKIPPED,
    PREVIOUS,
}
