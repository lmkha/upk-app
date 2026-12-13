package com.example.upk.core.ui.tutorial.model

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.upk.core.ui.tutorial.TutorialOverlay
import com.example.upk.core.ui.tutorial.TutorialSegmentScaffold
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_REVEAL_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_SETTLE_DELAY_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_STEP_CORNER_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_STEP_RECT_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_TOOLTIP_MOVE_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.TutorialScrimEffect
import com.example.upk.core.ui.tutorial.effect.TutorialTapHintEffect
import com.example.upk.core.ui.tutorial.effect.TutorialTooltipTransition

/**
 * Timing and easing configuration for [TutorialOverlay] reveal, step interpolation, and exit.
 */
@Immutable
data class TutorialMotionSpec(
    val settleDelayMs: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS,
    val segmentHandoffSettleDelayMs: Long = settleDelayMs,
    val enterDurationMs: Int = DEFAULT_TUTORIAL_REVEAL_DURATION_MS,
    val exitDurationMs: Int = DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS,
    val enterEasing: Easing = FastOutSlowInEasing,
    val exitEasing: Easing = FastOutSlowInEasing,
    val stepRectDurationMs: Int = DEFAULT_TUTORIAL_STEP_RECT_DURATION_MS,
    val stepCornerDurationMs: Int = DEFAULT_TUTORIAL_STEP_CORNER_DURATION_MS,
    val tooltipMoveDurationMs: Int = DEFAULT_TUTORIAL_TOOLTIP_MOVE_DURATION_MS,
    val stepEasing: Easing = FastOutSlowInEasing,
    val respectReducedMotion: Boolean = true,
) {
    init {
        require(settleDelayMs >= 0L) { "settleDelayMs must be >= 0" }
        require(segmentHandoffSettleDelayMs >= 0L) { "segmentHandoffSettleDelayMs must be >= 0" }
        require(enterDurationMs >= 0) { "enterDurationMs must be >= 0" }
        require(exitDurationMs >= 0) { "exitDurationMs must be >= 0" }
        require(stepRectDurationMs >= 0) { "stepRectDurationMs must be >= 0" }
        require(stepCornerDurationMs >= 0) { "stepCornerDurationMs must be >= 0" }
        require(tooltipMoveDurationMs >= 0) { "tooltipMoveDurationMs must be >= 0" }
    }

    companion object {
        val Default = TutorialMotionSpec()

        val Instant = TutorialMotionSpec(
            settleDelayMs = 0L,
            segmentHandoffSettleDelayMs = 0L,
            enterDurationMs = 0,
            exitDurationMs = 0,
            stepRectDurationMs = 0,
            stepCornerDurationMs = 0,
            tooltipMoveDurationMs = 0,
        )
    }
}

/**
 * Visual and motion configuration for [TutorialOverlay] and [TutorialSegmentScaffold].
 *
 * Provide flow-level or segment-level defaults via [LocalTutorialOverlayConfig].
 */
@Immutable
data class TutorialOverlayConfig(
    val scrimColor: Color? = null,
    val targetPadding: Dp = 4.dp,
    val scrimEffect: TutorialScrimEffect = TutorialScrimEffect.CornerIris,
    val tooltipTransition: TutorialTooltipTransition = TutorialTooltipTransition.FadeSlideUp(),
    val tapHintEffect: TutorialTapHintEffect = TutorialTapHintEffect.PulseRipple(),
    val tooltipPlacement: TutorialTooltipPlacement = TutorialTooltipPlacement.Auto,
    val motion: TutorialMotionSpec = TutorialMotionSpec.Default,
) {
    companion object {
        val Default = TutorialOverlayConfig()
    }
}

val LocalTutorialOverlayConfig = compositionLocalOf { TutorialOverlayConfig.Default }
