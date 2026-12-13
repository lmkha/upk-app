package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialBackBehavior
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.state.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.state.rememberTutorialOverlayState

/**
 * Shared scaffold for a tutorial segment screen driven by a [TutorialSegmentController].
 *
 * Maps `controller.activeStepIndex` into `steps`, provides [LocalTutorialOverlayState], scrolls
 * targets into view, and forwards step actions and `onExitAnimationFinished` directly to
 * `controller`.
 */
@Composable
fun <Step : TutorialSegmentStep> TutorialSegmentScaffold(
    controller: TutorialSegmentController,
    steps: List<Step>,
    tooltipContent: (Step) -> TutorialTooltipContent,
    modifier: Modifier = Modifier,
    backBehavior: TutorialBackBehavior = TutorialBackBehavior.STEP_BACK_OR_DISMISS,
    onRequestScrollToTarget: ((Step) -> Unit)? = null,
    overlayConfig: TutorialOverlayConfig = LocalTutorialOverlayConfig.current,
    content: @Composable () -> Unit,
) {
    val currentStep = controller.activeStepIndex?.let { steps.getOrNull(it) }
    TutorialSegmentScaffold(
        currentStep = currentStep,
        tooltipContent = tooltipContent,
        onNextClick = controller::next,
        onDismissClick = controller::skip,
        modifier = modifier,
        canGoBack = controller.canGoBack,
        onPreviousClick = controller::previous,
        backBehavior = backBehavior,
        onRequestScrollToTarget = onRequestScrollToTarget,
        overlayConfig = overlayConfig,
        onExitAnimationFinished = controller::onExitAnimationFinished,
        content = content,
    )
}

/**
 * Low-level shared scaffold for a tutorial segment screen. Provides [LocalTutorialOverlayState],
 * brings active targets into view, and renders [TutorialOverlay] over `content`.
 */
@Composable
fun <Step : TutorialSegmentStep> TutorialSegmentScaffold(
    currentStep: Step?,
    tooltipContent: (Step) -> TutorialTooltipContent,
    onNextClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
    canGoBack: Boolean = false,
    onPreviousClick: (() -> Unit)? = null,
    backBehavior: TutorialBackBehavior = TutorialBackBehavior.STEP_BACK_OR_DISMISS,
    onRequestScrollToTarget: ((Step) -> Unit)? = null,
    overlayConfig: TutorialOverlayConfig = LocalTutorialOverlayConfig.current,
    onExitAnimationFinished: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val overlayState = rememberTutorialOverlayState()
    val currentStepState by rememberUpdatedState(currentStep)

    LaunchedEffect(currentStep) {
        currentStep?.let { step ->
            overlayState.bringIntoView(step.targetKey)
        }
    }

    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            content()

            TutorialOverlay(
                stepKey = currentStep,
                targetBoundsInWindow = currentStep?.let { overlayState.boundsFor(it.targetKey) },
                content = currentStep?.let(tooltipContent),
                onNextClick = onNextClick,
                onDismissClick = onDismissClick,
                onPreviousClick = if (canGoBack) onPreviousClick else null,
                backBehavior = backBehavior,
                onRequestScrollToTarget = onRequestScrollToTarget?.let { callback ->
                    { _ ->
                        currentStepState?.let(callback)
                    }
                },
                config = overlayConfig,
                dismissKey = null,
                onExitAnimationFinished = onExitAnimationFinished,
            )
        }
    }
}
