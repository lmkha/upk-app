package com.example.upk.core.ui.tutorial.effect

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.upk.core.ui.tutorial.component.TutorialTooltipCard

/**
 * Graphics-layer strategy controlling how [TutorialTooltipCard] animates in and out alongside
 * the overlay `revealProgress`.
 */
@Immutable
fun interface TutorialTooltipTransition {
    fun GraphicsLayerScope.applyReveal(
        revealProgress: Float,
        density: Density,
    )

    /** Fades the tooltip in while sliding it upward by [slideDistance] after [startFraction]. */
    @Immutable
    data class FadeSlideUp(
        val startFraction: Float = TOOLTIP_REVEAL_START_FRACTION,
        val slideDistance: Dp = 8.dp,
    ) : TutorialTooltipTransition {
        init {
            require(startFraction in 0f..<1f) { "startFraction must be in [0, 1)" }
        }

        override fun GraphicsLayerScope.applyReveal(
            revealProgress: Float,
            density: Density,
        ) {
            val revealAlpha = resolveStaggeredRevealAlpha(revealProgress, startFraction)
            alpha = revealAlpha
            translationY = (1f - revealAlpha) * with(density) { slideDistance.toPx() }
        }
    }

    /** Fades the tooltip in without translation after [startFraction]. */
    @Immutable
    data class FadeOnly(
        val startFraction: Float = 0.35f,
    ) : TutorialTooltipTransition {
        init {
            require(startFraction in 0f..<1f) { "startFraction must be in [0, 1)" }
        }

        override fun GraphicsLayerScope.applyReveal(
            revealProgress: Float,
            density: Density,
        ) {
            alpha = resolveStaggeredRevealAlpha(revealProgress, startFraction)
        }
    }

    /** Fades and scales the tooltip from [initialScale] to `1f` after [startFraction]. */
    @Immutable
    data class ScalePop(
        val startFraction: Float = 0.45f,
        val initialScale: Float = 0.92f,
    ) : TutorialTooltipTransition {
        init {
            require(startFraction in 0f..<1f) { "startFraction must be in [0, 1)" }
            require(initialScale in 0f..1f) { "initialScale must be in [0, 1]" }
        }

        override fun GraphicsLayerScope.applyReveal(
            revealProgress: Float,
            density: Density,
        ) {
            val revealAlpha = resolveStaggeredRevealAlpha(revealProgress, startFraction)
            val scale = initialScale + (1f - initialScale) * revealAlpha
            alpha = revealAlpha
            scaleX = scale
            scaleY = scale
        }
    }

    /** Renders the tooltip at full opacity and resting position without transition. */
    data object None : TutorialTooltipTransition {
        override fun GraphicsLayerScope.applyReveal(
            revealProgress: Float,
            density: Density,
        ) {
            alpha = 1f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
        }
    }
}
