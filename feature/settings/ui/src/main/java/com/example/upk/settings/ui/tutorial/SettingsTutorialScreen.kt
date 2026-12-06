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
import com.example.upk.core.ui.tutorial.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.TutorialOverlay
import com.example.upk.core.ui.tutorial.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.rememberTutorialOverlayState
import com.example.upk.settings.ui.SettingsContent

@Composable
fun SettingsTutorialScreen(
    onContinueToHome: () -> Unit,
    onSkipped: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnContinueToHome by rememberUpdatedState(onContinueToHome)
    val currentOnSkipped by rememberUpdatedState(onSkipped)

    LaunchedEffect(uiState.exit) {
        when (uiState.exit) {
            SettingsTutorialExit.CONTINUE_TO_HOME -> currentOnContinueToHome()
            SettingsTutorialExit.SKIPPED -> currentOnSkipped()
            null -> Unit
        }
    }

    SettingsTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
internal fun SettingsTutorialContent(
    uiState: SettingsTutorialUiState,
    onIntent: (SettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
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
                content = step?.toTooltipContent(),
                onNextClick = { onIntent(SettingsTutorialIntent.NextClicked) },
                onDismissClick = { onIntent(SettingsTutorialIntent.SkipClicked) },
                settleDelayMs = settleDelayMs,
            )
        }
    }
}

private fun SettingsTutorialStep.toTooltipContent(): TutorialTooltipContent = when (this) {
    SettingsTutorialStep.SELECT_DARK -> TutorialTooltipContent(
        title = "Try Dark mode",
        description = "Tap Dark to preview a darker theme that is easier on your eyes in low light.",
        nextLabel = "Next",
    )
    SettingsTutorialStep.SELECT_LIGHT -> TutorialTooltipContent(
        title = "Try Light mode",
        description = "Tap Light to switch to a bright appearance.",
        nextLabel = "Next",
    )
    SettingsTutorialStep.SELECT_SYSTEM -> TutorialTooltipContent(
        title = "Match your device",
        description = "Tap System to follow your device theme automatically.",
        nextLabel = "Next",
    )
    SettingsTutorialStep.TAP_BACK -> TutorialTooltipContent(
        title = "Return to Home",
        description = "Tap Back in the top-left corner to go back to the Home screen.",
        nextLabel = "Next",
    )
}
