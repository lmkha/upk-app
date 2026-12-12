package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

internal data class SpotlightCutout(
    val rect: Rect,
    val cornerRadiusPx: Float,
)

internal fun computeSpotlightCutout(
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
        left = lerpFloat(startRect.left, paddedTargetRect.left, t),
        top = lerpFloat(startRect.top, paddedTargetRect.top, t),
        right = lerpFloat(startRect.right, paddedTargetRect.right, t),
        bottom = lerpFloat(startRect.bottom, paddedTargetRect.bottom, t),
    )
    return SpotlightCutout(
        rect = rect,
        cornerRadiusPx = lerpFloat(startRadius, targetCornerRadiusPx, t),
    )
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

@Composable
internal fun SpotlightScrim(
    targetRect: Rect,
    modifier: Modifier = Modifier,
    scrimColor: Color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f),
    cornerRadius: Dp = 12.dp,
    targetPadding: Dp = 4.dp,
    revealProgress: () -> Float = { 1f },
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        drawRect(color = scrimColor)

        val paddingPx = targetPadding.toPx()
        val padded = targetRect.inflate(paddingPx)
        val targetCornerRadiusPx = cornerRadius.toPx()
        val cutout = computeSpotlightCutout(
            canvasWidth = size.width,
            canvasHeight = size.height,
            paddedTargetRect = padded,
            targetCornerRadiusPx = targetCornerRadiusPx,
            revealProgress = revealProgress(),
        )

        drawRoundRect(
            color = Color.Transparent,
            topLeft = cutout.rect.topLeft,
            size = cutout.rect.size,
            cornerRadius = CornerRadius(cutout.cornerRadiusPx, cutout.cornerRadiusPx),
            blendMode = BlendMode.Clear,
        )
    }
}
