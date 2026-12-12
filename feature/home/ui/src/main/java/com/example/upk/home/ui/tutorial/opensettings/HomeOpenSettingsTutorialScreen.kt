package com.example.upk.home.ui.tutorial.opensettings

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

    HomeOpenSettingsTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        progress = progress,
        isFinalSegment = isFinalSegment,
    )
}

@Composable
internal fun HomeOpenSettingsTutorialContent(
    uiState: HomeOpenSettingsTutorialUiState,
    onIntent: (HomeOpenSettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = true,
    settleDelayMs: Long = 80L,
) {
    val overlayState = rememberTutorialOverlayState()
    val step = uiState.currentStep

    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            HomeContent(
                onNavigateToSettings = {
                    onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)
                },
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
                onNextClick = { onIntent(HomeOpenSettingsTutorialIntent.NextClicked) },
                onDismissClick = { onIntent(HomeOpenSettingsTutorialIntent.SkipClicked) },
                onPreviousClick = if (uiState.canGoBack) {
                    { onIntent(HomeOpenSettingsTutorialIntent.PreviousClicked) }
                } else {
                    null
                },
                settleDelayMs = settleDelayMs,
            )
        }
    }
}

private fun HomeOpenSettingsTutorialStep.toTooltipContent(
    isFinalSegment: Boolean,
    progress: TutorialProgress?,
    canGoBack: Boolean,
): TutorialTooltipContent {
    val previousLabel = if (canGoBack) "Previous" else null
    return when (this) {
        HomeOpenSettingsTutorialStep.OPEN_SETTINGS -> TutorialTooltipContent(
            title = "Open Settings",
            description = "Tap Open Settings anytime to adjust your preferences.",
            nextLabel = if (isFinalSegment) "Done" else "Next",
            previousLabel = previousLabel,
            progress = progress,
        )
    }
}
