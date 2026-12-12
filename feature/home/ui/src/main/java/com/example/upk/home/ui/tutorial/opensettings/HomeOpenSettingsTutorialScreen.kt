package com.example.upk.home.ui.tutorial.opensettings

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
import com.example.upk.home.ui.HomeContent

@Composable
fun HomeOpenSettingsTutorialScreen(
    onSegmentCompleted: () -> Unit,
    onSkipped: () -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = true,
    canGoBackToPreviousSegment: Boolean = false,
    startAtLastStep: Boolean = false,
    onPreviousSegment: () -> Unit = {},
    onStepChanged: (Int) -> Unit = {},
    settleDelayMs: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS,
    animateInitialReveal: Boolean = true,
    viewModel: HomeOpenSettingsTutorialViewModel = hiltViewModel<
        HomeOpenSettingsTutorialViewModel,
        HomeOpenSettingsTutorialViewModel.Factory,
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

    HomeOpenSettingsTutorialContent(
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
internal fun HomeOpenSettingsTutorialContent(
    uiState: HomeOpenSettingsTutorialUiState,
    onIntent: (HomeOpenSettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = true,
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
        onNextClick = { onIntent(HomeOpenSettingsTutorialIntent.NextClicked) },
        onDismissClick = { onIntent(HomeOpenSettingsTutorialIntent.SkipClicked) },
        modifier = modifier,
        canGoBack = uiState.canGoBack,
        onPreviousClick = { onIntent(HomeOpenSettingsTutorialIntent.PreviousClicked) },
        settleDelayMs = settleDelayMs,
        animateInitialReveal = animateInitialReveal,
        exit = uiState.exit,
        currentStepIndex = uiState.currentStepIndex,
        onSegmentCompleted = onSegmentCompleted,
        onSkipped = onSkipped,
        onPreviousSegment = onPreviousSegment,
        onStepChanged = onStepChanged,
    ) {
        HomeContent(
            onNavigateToSettings = {
                onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun HomeOpenSettingsTutorialStep.toTooltipContent(
    isFinalSegment: Boolean,
    progress: TutorialProgress?,
    previousLabel: String?,
): TutorialTooltipContent = when (this) {
    HomeOpenSettingsTutorialStep.OPEN_SETTINGS -> TutorialTooltipContent(
        title = "Open Settings",
        description = "Tap Open Settings anytime to adjust your preferences.",
        previousLabel = previousLabel,
        progress = progress,
        isFinalStep = isFinalSegment,
    )
}
