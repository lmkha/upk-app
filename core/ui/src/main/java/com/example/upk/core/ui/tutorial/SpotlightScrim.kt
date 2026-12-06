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

@Composable
internal fun SpotlightScrim(
    targetRect: Rect,
    modifier: Modifier = Modifier,
    scrimColor: Color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f),
    cornerRadius: Dp = 12.dp,
    targetPadding: Dp = 4.dp,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        drawRect(color = scrimColor)

        val paddingPx = targetPadding.toPx()
        val padded = targetRect.inflate(paddingPx)
        val radiusPx = cornerRadius.toPx()

        drawRoundRect(
            color = Color.Transparent,
            topLeft = padded.topLeft,
            size = padded.size,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            blendMode = BlendMode.Clear,
        )
    }
}
