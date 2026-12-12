package com.example.upk.core.ui.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.upk.core.ui.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun TutorialOverlay(
    stepKey: Any?,
    targetBoundsInWindow: Rect?,
    content: TutorialTooltipContent?,
    onNextClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPreviousClick: (() -> Unit)? = null,
    backBehavior: TutorialBackBehavior = TutorialBackBehavior.STEP_BACK_OR_DISMISS,
    onRequestScrollToTarget: ((Any) -> Unit)? = null,
    scrimColor: Color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f),
    onDisplayed: () -> Unit = {},
    settleDelayMs: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS,
) {
    var settledBounds by remember { mutableStateOf<Rect?>(null) }
    var settledContent by remember { mutableStateOf<TutorialTooltipContent?>(null) }
    val currentOnDisplayed by rememberUpdatedState(onDisplayed)
    val currentOnRequestScrollToTarget by rememberUpdatedState(onRequestScrollToTarget)

    LaunchedEffect(stepKey, targetBoundsInWindow, content) {
        if (stepKey == null || content == null) {
            settledBounds = null
            settledContent = null
            return@LaunchedEffect
        }
        if (targetBoundsInWindow == null) {
            currentOnRequestScrollToTarget?.invoke(stepKey)
            // Keep the scrim and previous tooltip mounted while waiting for the next target.
            return@LaunchedEffect
        }
        if (settledBounds == null && settleDelayMs > 0L) {
            delay(settleDelayMs.milliseconds)
        }
        settledBounds = targetBoundsInWindow
        settledContent = content
        currentOnDisplayed()
    }

    val activeBounds = settledBounds ?: return
    val activeContent = settledContent ?: return

    BackHandler(
        onBack = resolveTutorialBackAction(
            behavior = backBehavior,
            onPreviousClick = onPreviousClick,
            onDismissClick = onDismissClick,
        ),
    )

    var overlayOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var overlayHeightPx by remember { mutableIntStateOf(0) }
    var tooltipHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val spacingPx = with(density) { 16.dp.roundToPx() }
    val topInsetPx = WindowInsets.safeDrawing.getTop(density)
    val bottomInsetPx = WindowInsets.safeDrawing.getBottom(density)

    val targetPadding = 4.dp
    val localTargetRect = activeBounds.translate(-overlayOriginInWindow)
    val animatedTargetRect by animateRectAsState(
        targetValue = localTargetRect,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "tutorialSpotlightRect",
    )
    val targetCornerRadius = when (val shape = activeContent.cutoutShape) {
        is SpotlightShape.RoundedRect -> shape.cornerRadius
        SpotlightShape.Circle -> with(density) {
            minOf(localTargetRect.width, localTargetRect.height).toDp() / 2f + targetPadding
        }
    }
    val animatedCornerRadius by animateDpAsState(
        targetValue = targetCornerRadius,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "tutorialSpotlightCornerRadius",
    )

    val overlayPaneTitle = stringResource(R.string.tutorial_overlay_pane_title)

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { paneTitle = overlayPaneTitle }
            .onGloballyPositioned { coordinates ->
                overlayOriginInWindow = coordinates.positionInWindow()
                overlayHeightPx = coordinates.size.height
            },
    ) {
        SpotlightScrim(
            targetRect = animatedTargetRect,
            scrimColor = scrimColor,
            cornerRadius = animatedCornerRadius,
            targetPadding = targetPadding,
        )

        TutorialTouchBlocker(
            targetRect = localTargetRect,
            touchMode = activeContent.touchMode,
        )

        TapHintIndicator(center = animatedTargetRect.center)

        val minTopPx = topInsetPx + spacingPx
        val maxTopPx = (overlayHeightPx - bottomInsetPx - tooltipHeightPx - spacingPx)
            .coerceAtLeast(minTopPx)
        val spaceBelow = overlayHeightPx - bottomInsetPx - localTargetRect.bottom.roundToInt()
        val placeAbove = tooltipHeightPx > 0 && spaceBelow < tooltipHeightPx + spacingPx * 2
        val targetTooltipTopPx = if (placeAbove) {
            (localTargetRect.top.roundToInt() - tooltipHeightPx - spacingPx)
                .coerceIn(minTopPx, maxTopPx)
        } else {
            (localTargetRect.bottom.roundToInt() + spacingPx)
                .coerceIn(minTopPx, maxTopPx)
        }
        val animatedTooltipTopPx by animateIntAsState(
            targetValue = targetTooltipTopPx,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
            label = "tutorialTooltipTop",
        )

        TutorialTooltipCard(
            title = activeContent.title,
            description = activeContent.description,
            onNextClick = onNextClick,
            onDismissClick = onDismissClick,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .offset { IntOffset(x = 0, y = animatedTooltipTopPx) }
                .onSizeChanged { tooltipHeightPx = it.height },
            nextLabel = activeContent.nextLabel,
            isFinalStep = activeContent.isFinalStep,
            previousLabel = activeContent.previousLabel,
            onPreviousClick = onPreviousClick,
            progress = activeContent.progress,
            closeContentDescription = activeContent.closeContentDescription,
        )
    }
}
