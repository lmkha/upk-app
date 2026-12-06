package com.example.upk.home.ui.tutorial.appearance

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
import com.example.upk.core.ui.tutorial.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.TutorialOverlay
import com.example.upk.core.ui.tutorial.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.rememberTutorialOverlayState
import com.example.upk.home.ui.HomeContent

@Composable
fun AppearanceHomeTutorialScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppearanceHomeTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(uiState.isFinished) {
        if (uiState.isFinished) {
            currentOnFinished()
        }
    }

    AppearanceHomeTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
internal fun AppearanceHomeTutorialContent(
    uiState: AppearanceHomeTutorialUiState,
    onIntent: (AppearanceHomeTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
    settleDelayMs: Long = 80L,
) {
    val overlayState = rememberTutorialOverlayState()
    val step = uiState.currentStep

    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            HomeContent(
                onNavigateToSettings = {
                    onIntent(AppearanceHomeTutorialIntent.OpenSettingsClicked)
                },
                modifier = Modifier.fillMaxSize(),
            )

            TutorialOverlay(
                stepKey = step,
                targetBoundsInWindow = step?.let { overlayState.boundsFor(it.targetKey) },
                content = step?.toTooltipContent(),
                onNextClick = { onIntent(AppearanceHomeTutorialIntent.NextClicked) },
                onDismissClick = { onIntent(AppearanceHomeTutorialIntent.SkipClicked) },
                settleDelayMs = settleDelayMs,
            )
        }
    }
}

private fun AppearanceHomeTutorialStep.toTooltipContent(): TutorialTooltipContent = when (this) {
    AppearanceHomeTutorialStep.OPEN_SETTINGS -> TutorialTooltipContent(
        title = "Open Settings again",
        description = "Tap Open Settings anytime to return to your appearance preferences.",
        nextLabel = "Done",
    )
}
