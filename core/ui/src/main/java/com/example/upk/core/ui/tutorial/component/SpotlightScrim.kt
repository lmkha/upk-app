package com.example.upk.core.ui.tutorial.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.upk.core.ui.tutorial.effect.TutorialScrimEffect

@Composable
internal fun SpotlightScrim(
    targetRect: Rect,
    modifier: Modifier = Modifier,
    scrimColor: Color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f),
    cornerRadius: Dp = 12.dp,
    targetPadding: Dp = 4.dp,
    scrimEffect: TutorialScrimEffect = TutorialScrimEffect.CornerIris,
    revealProgress: () -> Float = { 1f },
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val padded = targetRect.inflate(targetPadding.toPx())
        val targetCornerRadiusPx = cornerRadius.toPx()
        with(scrimEffect) {
            drawScrim(
                scrimColor = scrimColor,
                paddedTargetRect = padded,
                targetCornerRadiusPx = targetCornerRadiusPx,
                revealProgress = revealProgress(),
            )
        }
    }
}
