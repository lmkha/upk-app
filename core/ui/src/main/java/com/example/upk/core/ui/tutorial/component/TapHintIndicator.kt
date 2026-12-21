package com.example.upk.core.ui.tutorial.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
internal fun TapHintIndicator(
    center: Offset,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.tertiary,
    alpha: () -> Float = { 1f },
) {
    val transition = rememberInfiniteTransition(label = "tutorialTapHint")
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "tutorialTapPulse",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val currentAlpha = alpha().coerceIn(0f, 1f)
        if (currentAlpha <= 0f) return@Canvas

        val innerRadius = 10.dp.toPx()
        val maxRippleRadius = 26.dp.toPx()
        val currentRippleRadius = innerRadius + (maxRippleRadius - innerRadius) * pulseProgress
        val rippleAlpha = (1f - pulseProgress) * 0.7f * currentAlpha

        drawCircle(
            color = accentColor.copy(alpha = rippleAlpha),
            radius = currentRippleRadius,
            center = center,
            style = Stroke(width = 2.5.dp.toPx()),
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.85f * currentAlpha),
            radius = innerRadius,
            center = center,
        )
    }
}
