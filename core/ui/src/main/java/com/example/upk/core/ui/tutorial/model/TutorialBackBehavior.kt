package com.example.upk.core.ui.tutorial.model

import com.example.upk.core.ui.tutorial.TutorialOverlay

/**
 * Configures how system back presses behave while a [TutorialOverlay] is visible.
 */
enum class TutorialBackBehavior {
    /** Moves to the previous step when available, or dismisses the tutorial on the first step. */
    STEP_BACK_OR_DISMISS,

    /** Always dismisses or skips the tutorial regardless of whether a previous step exists. */
    ALWAYS_DISMISS,
}

internal fun resolveTutorialBackAction(
    behavior: TutorialBackBehavior,
    onPreviousClick: (() -> Unit)?,
    onDismissClick: () -> Unit,
): () -> Unit = when (behavior) {
    TutorialBackBehavior.STEP_BACK_OR_DISMISS -> onPreviousClick ?: onDismissClick
    TutorialBackBehavior.ALWAYS_DISMISS -> onDismissClick
}
