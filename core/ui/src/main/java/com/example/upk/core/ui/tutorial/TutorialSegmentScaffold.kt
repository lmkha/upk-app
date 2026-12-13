package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.upk.core.domain.tutorial.TutorialSegmentExit
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialBackBehavior
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.state.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.state.rememberTutorialOverlayState

/**
 * Dispatches segment exit outcomes and active step index changes to the enclosing coordinator.
 */
@Composable
fun TutorialSegmentEffects(
    exit: TutorialSegmentExit?,
    currentStepIndex: Int?,
    onSegmentCompleted: () -> Unit,
    onSkipped: () -> Unit,
    onPreviousSegment: () -> Unit = {},
    onStepChanged: (Int) -> Unit = {},
) {
    val currentOnSegmentCompleted by rememberUpdatedState(onSegmentCompleted)
    val currentOnSkipped by rememberUpdatedState(onSkipped)
    val currentOnPreviousSegment by rememberUpdatedState(onPreviousSegment)
    val currentOnStepChanged by rememberUpdatedState(onStepChanged)

    LaunchedEffect(exit) {
        when (exit) {
            TutorialSegmentExit.COMPLETED -> currentOnSegmentCompleted()
            TutorialSegmentExit.SKIPPED -> currentOnSkipped()
            TutorialSegmentExit.PREVIOUS -> currentOnPreviousSegment()
            null -> Unit
        }
    }

    LaunchedEffect(currentStepIndex) {
        currentStepIndex?.let { stepIndex ->
            currentOnStepChanged(stepIndex)
        }
    }
}

/**
 * Shared scaffold for a tutorial segment screen. Provides [LocalTutorialOverlayState], wires
 * coordinator effects via [TutorialSegmentEffects], and renders [TutorialOverlay] over [content].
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
    exit: TutorialSegmentExit? = null,
    currentStepIndex: Int? = null,
    onSegmentCompleted: () -> Unit = {},
    onSkipped: () -> Unit = {},
    onPreviousSegment: () -> Unit = {},
    onStepChanged: (Int) -> Unit = {},
    content: @Composable () -> Unit,
) {
    var completedExit by remember { mutableStateOf<TutorialSegmentExit?>(null) }
    if (exit == null && completedExit != null) {
        completedExit = null
    }
    val currentExit by rememberUpdatedState(exit)
    val dispatchExit = if (exit != null && completedExit == exit) exit else null

    TutorialSegmentEffects(
        exit = dispatchExit,
        currentStepIndex = currentStepIndex,
        onSegmentCompleted = onSegmentCompleted,
        onSkipped = onSkipped,
        onPreviousSegment = onPreviousSegment,
        onStepChanged = onStepChanged,
    )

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
                dismissKey = exit,
                onExitAnimationFinished = {
                    currentExit?.let { completedExit = it }
                },
            )
        }
    }
}
