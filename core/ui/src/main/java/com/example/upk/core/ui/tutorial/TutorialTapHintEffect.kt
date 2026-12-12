package com.example.upk.core.ui.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Strategy rendering the tap/focus indicator over the spotlighted target inside [TutorialOverlay].
 * Can be configured globally via [TutorialOverlayConfig] or overridden per step via
 * [TutorialTooltipContent.tapHintOverride].
 */
@Immutable
interface TutorialTapHintEffect {
    @Composable
    fun Render(
        targetRect: Rect,
        revealProgress: () -> Float,
        modifier: Modifier,
    )

    /** Pulsing circular ripple centered on [targetRect], staggered after [startFraction]. */
    @Immutable
    data class PulseRipple(
        val accentColor: Color? = null,
        val startFraction: Float = TOOLTIP_REVEAL_START_FRACTION,
    ) : TutorialTapHintEffect {
        init {
            require(startFraction in 0f..<1f) { "startFraction must be in [0, 1)" }
        }

        @Composable
        override fun Render(
            targetRect: Rect,
            revealProgress: () -> Float,
            modifier: Modifier,
        ) {
            TapHintIndicator(
                center = targetRect.center,
                accentColor = accentColor ?: MaterialTheme.colorScheme.tertiary,
                modifier = modifier.graphicsLayer {
                    alpha = resolveStaggeredRevealAlpha(revealProgress(), startFraction)
                },
            )
        }
    }

    /** Omits the tap hint indicator completely (useful for informational steps). */
    data object None : TutorialTapHintEffect {
        @Composable
        override fun Render(
            targetRect: Rect,
            revealProgress: () -> Float,
            modifier: Modifier,
        ) = Unit
    }
}
