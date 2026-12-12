package com.example.upk.core.ui.tutorial

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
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
    animateInitialReveal: Boolean = true,
    revealDurationMs: Int = DEFAULT_TUTORIAL_REVEAL_DURATION_MS,
    animateExitReveal: Boolean = animateInitialReveal,
    exitRevealDurationMs: Int = DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS,
    dismissKey: Any? = null,
    onExitAnimationFinished: () -> Unit = {},
) {
    var settledBounds by remember { mutableStateOf<Rect?>(null) }
    var settledContent by remember { mutableStateOf<TutorialTooltipContent?>(null) }
    var isExiting by remember { mutableStateOf(false) }
    val currentOnDisplayed by rememberUpdatedState(onDisplayed)
    val currentOnRequestScrollToTarget by rememberUpdatedState(onRequestScrollToTarget)
    val currentOnExitAnimationFinished by rememberUpdatedState(onExitAnimationFinished)

    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val shouldAnimateReveal = animateInitialReveal && !reducedMotion && revealDurationMs > 0
    val shouldAnimateExit = animateExitReveal && !reducedMotion && exitRevealDurationMs > 0
    var hasCompletedInitialReveal by rememberSaveable { mutableStateOf(!shouldAnimateReveal) }
    val revealProgress = remember { Animatable(if (hasCompletedInitialReveal) 1f else 0f) }

    LaunchedEffect(stepKey, targetBoundsInWindow, content, dismissKey) {
        if (stepKey == null || content == null) {
            if (settledBounds != null) {
                if (shouldAnimateExit) {
                    isExiting = true
                    val durationMs = resolveRemainingRevealDurationMs(
                        currentProgress = revealProgress.value,
                        targetProgress = 0f,
                        fullDurationMs = exitRevealDurationMs,
                    )
                    if (durationMs > 0) {
                        revealProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = durationMs,
                                easing = FastOutSlowInEasing,
                            ),
                        )
                    } else {
                        revealProgress.snapTo(0f)
                    }
                } else {
                    revealProgress.snapTo(0f)
                }
                settledBounds = null
                settledContent = null
                isExiting = false
            }
            currentOnExitAnimationFinished()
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
        isExiting = false
        settledBounds = targetBoundsInWindow
        settledContent = content
        currentOnDisplayed()
        if (!hasCompletedInitialReveal || revealProgress.value < 1f) {
            if (!shouldAnimateReveal || hasCompletedInitialReveal) {
                revealProgress.snapTo(1f)
                hasCompletedInitialReveal = true
            } else {
                val durationMs = resolveRemainingRevealDurationMs(
                    currentProgress = revealProgress.value,
                    targetProgress = 1f,
                    fullDurationMs = revealDurationMs,
                )
                if (durationMs > 0) {
                    revealProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = durationMs,
                            easing = FastOutSlowInEasing,
                        ),
                    )
                } else {
                    revealProgress.snapTo(1f)
                }
                hasCompletedInitialReveal = true
            }
        }
    }

    val activeBounds = settledBounds ?: return
    val activeContent = settledContent ?: return

    BackHandler(
        enabled = !isExiting,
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
            revealProgress = { revealProgress.value },
        )

        TutorialTouchBlocker(
            targetRect = localTargetRect,
            touchMode = if (isExiting) {
                TutorialTouchMode.INTERCEPT_ALL
            } else {
                activeContent.touchMode
            },
        )

        TapHintIndicator(
            center = animatedTargetRect.center,
            modifier = Modifier.graphicsLayer {
                alpha = resolveTooltipRevealAlpha(revealProgress.value)
            },
        )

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
        val tooltipRevealOffsetPx = with(density) { 8.dp.toPx() }

        TutorialTooltipCard(
            title = activeContent.title,
            description = activeContent.description,
            onNextClick = onNextClick,
            onDismissClick = onDismissClick,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .offset { IntOffset(x = 0, y = animatedTooltipTopPx) }
                .graphicsLayer {
                    val revealAlpha = resolveTooltipRevealAlpha(revealProgress.value)
                    alpha = revealAlpha
                    translationY = (1f - revealAlpha) * tooltipRevealOffsetPx
                }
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

private fun isReducedMotionEnabled(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
} catch (_: Exception) {
    false
}
