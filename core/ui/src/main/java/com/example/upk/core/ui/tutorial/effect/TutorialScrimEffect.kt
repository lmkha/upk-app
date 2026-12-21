package com.example.upk.core.ui.tutorial.effect

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.upk.core.ui.tutorial.component.SpotlightScrim
import kotlin.math.hypot

/**
 * Draw-phase strategy that renders the tutorial scrim and spotlight cutout inside [SpotlightScrim].
 *
 * Implementations execute purely during the Canvas draw phase so animations driven by
 * `revealProgress` trigger zero recompositions.
 */
@Immutable
fun interface TutorialScrimEffect {
    fun DrawScope.drawScrim(
        scrimColor: Color,
        paddedTargetRect: Rect,
        targetCornerRadiusPx: Float,
        revealProgress: Float,
    )

    /**
     * Sweeps the scrim inward from all four screen corners as a circumscribed circular cutout
     * contracts into `paddedTargetRect`.
     */
    data object CornerIris : TutorialScrimEffect {
        override fun DrawScope.drawScrim(
            scrimColor: Color,
            paddedTargetRect: Rect,
            targetCornerRadiusPx: Float,
            revealProgress: Float,
        ) {
            val cutout = computeCornerIrisCutout(
                canvasWidth = size.width,
                canvasHeight = size.height,
                paddedTargetRect = paddedTargetRect,
                targetCornerRadiusPx = targetCornerRadiusPx,
                revealProgress = revealProgress,
            )
            drawScrimWithCutout(
                scrimColor = scrimColor,
                cutoutRect = cutout.rect,
                cornerRadiusPx = cutout.cornerRadiusPx,
            )
        }
    }

    /** Fades the scrim alpha while keeping `paddedTargetRect` cleanly cut out. */
    data object Fade : TutorialScrimEffect {
        override fun DrawScope.drawScrim(
            scrimColor: Color,
            paddedTargetRect: Rect,
            targetCornerRadiusPx: Float,
            revealProgress: Float,
        ) {
            val t = revealProgress.coerceIn(0f, 1f)
            if (t <= 0f) return
            drawScrimWithCutout(
                scrimColor = scrimColor.copy(alpha = resolveFadeScrimAlpha(scrimColor.alpha, t)),
                cutoutRect = paddedTargetRect,
                cornerRadiusPx = targetCornerRadiusPx,
            )
        }
    }

    /** Fades the scrim while expanding the spotlight cutout outward from the target center. */
    data object ExpandFromTarget : TutorialScrimEffect {
        override fun DrawScope.drawScrim(
            scrimColor: Color,
            paddedTargetRect: Rect,
            targetCornerRadiusPx: Float,
            revealProgress: Float,
        ) {
            val t = revealProgress.coerceIn(0f, 1f)
            if (t <= 0f) return
            val alphaColor = scrimColor.copy(alpha = resolveFadeScrimAlpha(scrimColor.alpha, t))
            val cutout = computeExpandFromTargetCutout(
                paddedTargetRect = paddedTargetRect,
                targetCornerRadiusPx = targetCornerRadiusPx,
                revealProgress = t,
            )
            if (cutout.rect.width > 0f && cutout.rect.height > 0f) {
                drawScrimWithCutout(
                    scrimColor = alphaColor,
                    cutoutRect = cutout.rect,
                    cornerRadiusPx = cutout.cornerRadiusPx,
                )
            } else {
                drawRect(color = alphaColor)
            }
        }
    }

    /** Draws the scrim and target cutout immediately at full opacity regardless of `revealProgress`. */
    data object None : TutorialScrimEffect {
        override fun DrawScope.drawScrim(
            scrimColor: Color,
            paddedTargetRect: Rect,
            targetCornerRadiusPx: Float,
            revealProgress: Float,
        ) {
            drawScrimWithCutout(
                scrimColor = scrimColor,
                cutoutRect = paddedTargetRect,
                cornerRadiusPx = targetCornerRadiusPx,
            )
        }
    }
}

private fun DrawScope.drawScrimWithCutout(
    scrimColor: Color,
    cutoutRect: Rect,
    cornerRadiusPx: Float,
) {
    val cutoutPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = cutoutRect,
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            ),
        )
    }
    clipPath(path = cutoutPath, clipOp = ClipOp.Difference) {
        drawRect(color = scrimColor)
    }
}

internal data class SpotlightCutout(
    val rect: Rect,
    val cornerRadiusPx: Float,
)

internal fun computeCornerIrisCutout(
    canvasWidth: Float,
    canvasHeight: Float,
    paddedTargetRect: Rect,
    targetCornerRadiusPx: Float,
    revealProgress: Float,
): SpotlightCutout {
    val t = revealProgress.coerceIn(0f, 1f)
    if (t >= 1f || canvasWidth <= 0f || canvasHeight <= 0f) {
        return SpotlightCutout(
            rect = paddedTargetRect,
            cornerRadiusPx = targetCornerRadiusPx,
        )
    }

    val centerX = canvasWidth / 2f
    val centerY = canvasHeight / 2f
    val startRadius = hypot(centerX, centerY) + 1f
    val startRect = Rect(
        left = centerX - startRadius,
        top = centerY - startRadius,
        right = centerX + startRadius,
        bottom = centerY + startRadius,
    )

    val rect = Rect(
        left = interpolateFloat(startRect.left, paddedTargetRect.left, t),
        top = interpolateFloat(startRect.top, paddedTargetRect.top, t),
        right = interpolateFloat(startRect.right, paddedTargetRect.right, t),
        bottom = interpolateFloat(startRect.bottom, paddedTargetRect.bottom, t),
    )
    return SpotlightCutout(
        rect = rect,
        cornerRadiusPx = interpolateFloat(startRadius, targetCornerRadiusPx, t),
    )
}

internal fun computeExpandFromTargetCutout(
    paddedTargetRect: Rect,
    targetCornerRadiusPx: Float,
    revealProgress: Float,
): SpotlightCutout {
    val t = revealProgress.coerceIn(0f, 1f)
    if (t >= 1f) {
        return SpotlightCutout(
            rect = paddedTargetRect,
            cornerRadiusPx = targetCornerRadiusPx,
        )
    }

    val center = paddedTargetRect.center
    val rect = Rect(
        left = interpolateFloat(center.x, paddedTargetRect.left, t),
        top = interpolateFloat(center.y, paddedTargetRect.top, t),
        right = interpolateFloat(center.x, paddedTargetRect.right, t),
        bottom = interpolateFloat(center.y, paddedTargetRect.bottom, t),
    )
    return SpotlightCutout(
        rect = rect,
        cornerRadiusPx = interpolateFloat(0f, targetCornerRadiusPx, t),
    )
}

internal fun resolveFadeScrimAlpha(
    baseAlpha: Float,
    revealProgress: Float,
): Float = (baseAlpha * revealProgress.coerceIn(0f, 1f)).coerceIn(0f, 1f)

private fun interpolateFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
