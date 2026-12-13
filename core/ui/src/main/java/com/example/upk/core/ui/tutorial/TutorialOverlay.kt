package com.example.upk.core.ui.tutorial

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.upk.core.ui.tutorial.component.SpotlightScrim
import com.example.upk.core.ui.tutorial.component.TutorialTooltipCard
import com.example.upk.core.ui.tutorial.component.TutorialTouchBlocker
import com.example.upk.core.ui.tutorial.component.computeTooltipTopPx
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.SpotlightShape
import com.example.upk.core.ui.tutorial.model.TutorialBackBehavior
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.model.TutorialTouchMode
import com.example.upk.core.ui.tutorial.model.resolveTutorialBackAction
import com.example.upk.core.ui.tutorial.state.rememberTutorialOverlayMotionState
import kotlin.math.roundToInt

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
    onDisplayed: () -> Unit = {},
    config: TutorialOverlayConfig = LocalTutorialOverlayConfig.current,
    dismissKey: Any? = null,
    onExitAnimationFinished: () -> Unit = {},
) {
    val motionState = rememberTutorialOverlayMotionState(
        stepKey = stepKey,
        targetBoundsInWindow = targetBoundsInWindow,
        content = content,
        motion = config.motion,
        dismissKey = dismissKey,
        onDisplayed = onDisplayed,
        onRequestScrollToTarget = onRequestScrollToTarget,
        onExitAnimationFinished = onExitAnimationFinished,
    )

    val activeBounds = motionState.settledBounds ?: return
    val activeContent = motionState.settledContent ?: return

    BackHandler(
        enabled = !motionState.isExiting,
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

    val targetPadding = config.targetPadding
    val localTargetRect = activeBounds.translate(-overlayOriginInWindow)
    val animatedTargetRect by animateRectAsState(
        targetValue = localTargetRect,
        animationSpec = tween(
            durationMillis = config.motion.stepRectDurationMs,
            easing = config.motion.stepEasing,
        ),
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
        animationSpec = tween(
            durationMillis = config.motion.stepCornerDurationMs,
            easing = config.motion.stepEasing,
        ),
        label = "tutorialSpotlightCornerRadius",
    )

    val resolvedScrimColor = config.scrimColor ?: MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f)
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
            scrimColor = resolvedScrimColor,
            cornerRadius = animatedCornerRadius,
            targetPadding = targetPadding,
            scrimEffect = config.scrimEffect,
            revealProgress = motionState.revealProgress,
        )

        TutorialTouchBlocker(
            targetRect = localTargetRect,
            touchMode = if (motionState.isExiting) {
                TutorialTouchMode.INTERCEPT_ALL
            } else {
                activeContent.touchMode
            },
        )

        val tapHintEffect = activeContent.tapHintOverride ?: config.tapHintEffect
        tapHintEffect.Render(
            targetRect = animatedTargetRect,
            revealProgress = motionState.revealProgress,
            modifier = Modifier,
        )

        val placement = activeContent.tooltipPlacementOverride ?: config.tooltipPlacement
        val targetTooltipTopPx = computeTooltipTopPx(
            overlayHeightPx = overlayHeightPx,
            topInsetPx = topInsetPx,
            bottomInsetPx = bottomInsetPx,
            tooltipHeightPx = tooltipHeightPx,
            spacingPx = spacingPx,
            targetTopPx = localTargetRect.top.roundToInt(),
            targetBottomPx = localTargetRect.bottom.roundToInt(),
            placement = placement,
        )
        val animatedTooltipTopPx by animateIntAsState(
            targetValue = targetTooltipTopPx,
            animationSpec = tween(
                durationMillis = config.motion.tooltipMoveDurationMs,
                easing = config.motion.stepEasing,
            ),
            label = "tutorialTooltipTop",
        )
        val tooltipTransition = config.tooltipTransition

        TutorialTooltipCard(
            title = activeContent.title,
            description = activeContent.description,
            onNextClick = onNextClick,
            onDismissClick = onDismissClick,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .offset { IntOffset(x = 0, y = animatedTooltipTopPx) }
                .graphicsLayer {
                    with(tooltipTransition) {
                        applyReveal(
                            revealProgress = motionState.revealProgress(),
                            density = density,
                        )
                    }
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
