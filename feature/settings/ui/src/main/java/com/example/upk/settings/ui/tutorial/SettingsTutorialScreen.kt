package com.example.upk.settings.ui.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.upk.core.domain.tutorial.TutorialSegmentExit
import com.example.upk.core.ui.tutorial.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.TutorialOverlay
import com.example.upk.core.ui.tutorial.TutorialProgress
import com.example.upk.core.ui.tutorial.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.rememberTutorialOverlayState
import com.example.upk.settings.ui.SettingsContent

@Composable
fun SettingsTutorialScreen(
    onSegmentCompleted: () -> Unit,
    onSkipped: () -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = false,
    canGoBackToPreviousSegment: Boolean = false,
    startAtLastStep: Boolean = false,
    onPreviousSegment: () -> Unit = {},
    onStepChanged: (Int) -> Unit = {},
    viewModel: SettingsTutorialViewModel = hiltViewModel<
        SettingsTutorialViewModel,
        SettingsTutorialViewModel.Factory,
        >(
        creationCallback = { factory ->
            factory.create(
                startAtLastStep = startAtLastStep,
                canGoBackToPreviousSegment = canGoBackToPreviousSegment,
            )
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnSegmentCompleted by rememberUpdatedState(onSegmentCompleted)
    val currentOnSkipped by rememberUpdatedState(onSkipped)
    val currentOnPreviousSegment by rememberUpdatedState(onPreviousSegment)
    val currentOnStepChanged by rememberUpdatedState(onStepChanged)

    LaunchedEffect(uiState.exit) {
        when (uiState.exit) {
            TutorialSegmentExit.COMPLETED -> currentOnSegmentCompleted()
            TutorialSegmentExit.SKIPPED -> currentOnSkipped()
            TutorialSegmentExit.PREVIOUS -> currentOnPreviousSegment()
            null -> Unit
        }
    }

    LaunchedEffect(uiState.currentStepIndex) {
        uiState.currentStepIndex?.let { stepIndex ->
            currentOnStepChanged(stepIndex)
        }
    }

    SettingsTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        progress = progress,
        isFinalSegment = isFinalSegment,
    )
}

@Composable
internal fun SettingsTutorialContent(
    uiState: SettingsTutorialUiState,
    onIntent: (SettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = false,
    settleDelayMs: Long = 80L,
) {
    val overlayState = rememberTutorialOverlayState()
    val step = uiState.currentStep

    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            SettingsContent(
                uiState = uiState.sampleState,
                onIntent = { onIntent(SettingsTutorialIntent.SettingsAction(it)) },
                onBackClick = { onIntent(SettingsTutorialIntent.BackClicked) },
                modifier = Modifier.fillMaxSize(),
            )

            TutorialOverlay(
                stepKey = step,
                targetBoundsInWindow = step?.let { overlayState.boundsFor(it.targetKey) },
                content = step?.toTooltipContent(
                    isFinalSegment = isFinalSegment,
                    progress = progress,
                    canGoBack = uiState.canGoBack,
                ),
                onNextClick = { onIntent(SettingsTutorialIntent.NextClicked) },
                onDismissClick = { onIntent(SettingsTutorialIntent.SkipClicked) },
                onPreviousClick = if (uiState.canGoBack) {
                    { onIntent(SettingsTutorialIntent.PreviousClicked) }
                } else {
                    null
                },
                settleDelayMs = settleDelayMs,
            )
        }
    }
}

private fun SettingsTutorialStep.toTooltipContent(
    isFinalSegment: Boolean,
    progress: TutorialProgress?,
    canGoBack: Boolean,
): TutorialTooltipContent {
    val previousLabel = if (canGoBack) "Previous" else null
    return when (this) {
        SettingsTutorialStep.SELECT_DARK -> TutorialTooltipContent(
            title = "Try Dark mode",
            description = "Tap Dark to preview a darker theme that is easier on your eyes in low light.",
            nextLabel = "Next",
            previousLabel = previousLabel,
            progress = progress,
        )
        SettingsTutorialStep.SELECT_LIGHT -> TutorialTooltipContent(
            title = "Try Light mode",
            description = "Tap Light to switch to a bright appearance.",
            nextLabel = "Next",
            previousLabel = previousLabel,
            progress = progress,
        )
        SettingsTutorialStep.SELECT_SYSTEM -> TutorialTooltipContent(
            title = "Match your device",
            description = "Tap System to follow your device theme automatically.",
            nextLabel = "Next",
            previousLabel = previousLabel,
            progress = progress,
        )
        SettingsTutorialStep.TAP_BACK -> TutorialTooltipContent(
            title = "Return to Home",
            description = "Tap Back in the top-left corner to go back to the Home screen.",
            nextLabel = if (isFinalSegment) "Done" else "Next",
            previousLabel = previousLabel,
            progress = progress,
        )
    }
}
