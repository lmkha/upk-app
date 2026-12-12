package com.example.upk.settings.ui.tutorial

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.upk.core.ui.R as CoreUiR
import com.example.upk.core.ui.tutorial.DEFAULT_TUTORIAL_SETTLE_DELAY_MS
import com.example.upk.core.ui.tutorial.TutorialProgress
import com.example.upk.core.ui.tutorial.TutorialSegmentScaffold
import com.example.upk.core.ui.tutorial.TutorialTooltipContent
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
    settleDelayMs: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS,
    animateInitialReveal: Boolean = true,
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

    SettingsTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        progress = progress,
        isFinalSegment = isFinalSegment,
        settleDelayMs = settleDelayMs,
        animateInitialReveal = animateInitialReveal,
        onSegmentCompleted = onSegmentCompleted,
        onSkipped = onSkipped,
        onPreviousSegment = onPreviousSegment,
        onStepChanged = onStepChanged,
    )
}

@Composable
internal fun SettingsTutorialContent(
    uiState: SettingsTutorialUiState,
    onIntent: (SettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = false,
    settleDelayMs: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS,
    animateInitialReveal: Boolean = true,
    onSegmentCompleted: () -> Unit = {},
    onSkipped: () -> Unit = {},
    onPreviousSegment: () -> Unit = {},
    onStepChanged: (Int) -> Unit = {},
) {
    val previousLabel = if (uiState.canGoBack) {
        stringResource(CoreUiR.string.tutorial_action_previous)
    } else {
        null
    }

    TutorialSegmentScaffold(
        currentStep = uiState.currentStep,
        tooltipContent = { step ->
            step.toTooltipContent(
                isFinalSegment = isFinalSegment,
                progress = progress,
                previousLabel = previousLabel,
            )
        },
        onNextClick = { onIntent(SettingsTutorialIntent.NextClicked) },
        onDismissClick = { onIntent(SettingsTutorialIntent.SkipClicked) },
        modifier = modifier,
        canGoBack = uiState.canGoBack,
        onPreviousClick = { onIntent(SettingsTutorialIntent.PreviousClicked) },
        settleDelayMs = settleDelayMs,
        animateInitialReveal = animateInitialReveal,
        exit = uiState.exit,
        currentStepIndex = uiState.currentStepIndex,
        onSegmentCompleted = onSegmentCompleted,
        onSkipped = onSkipped,
        onPreviousSegment = onPreviousSegment,
        onStepChanged = onStepChanged,
    ) {
        SettingsContent(
            uiState = uiState.sampleState,
            onIntent = { onIntent(SettingsTutorialIntent.SettingsAction(it)) },
            onBackClick = { onIntent(SettingsTutorialIntent.BackClicked) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun SettingsTutorialStep.toTooltipContent(
    isFinalSegment: Boolean,
    progress: TutorialProgress?,
    previousLabel: String?,
): TutorialTooltipContent = when (this) {
    SettingsTutorialStep.SELECT_DARK -> TutorialTooltipContent(
        title = "Try Dark mode",
        description = "Tap Dark to preview a darker theme that is easier on your eyes in low light.",
        previousLabel = previousLabel,
        progress = progress,
    )
    SettingsTutorialStep.SELECT_LIGHT -> TutorialTooltipContent(
        title = "Try Light mode",
        description = "Tap Light to switch to a bright appearance.",
        previousLabel = previousLabel,
        progress = progress,
    )
    SettingsTutorialStep.SELECT_SYSTEM -> TutorialTooltipContent(
        title = "Match your device",
        description = "Tap System to follow your device theme automatically.",
        previousLabel = previousLabel,
        progress = progress,
    )
    SettingsTutorialStep.TAP_BACK -> TutorialTooltipContent(
        title = "Return to Home",
        description = "Tap Back in the top-left corner to go back to the Home screen.",
        previousLabel = previousLabel,
        progress = progress,
        isFinalStep = isFinalSegment,
    )
}
