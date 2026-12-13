package com.example.upk.settings.ui.tutorial

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.upk.core.ui.R as CoreUiR
import com.example.upk.core.ui.tutorial.TutorialSegmentController
import com.example.upk.core.ui.tutorial.TutorialSegmentEntry
import com.example.upk.core.ui.tutorial.TutorialSegmentScaffold
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import com.example.upk.settings.ui.SettingsContent

object SettingsTutorialSegment : TutorialSegmentEntry {
    override val stepCount: Int = SettingsTutorialStep.entries.size

    @Composable
    override fun Content(
        controller: TutorialSegmentController,
        modifier: Modifier,
    ) {
        SettingsTutorialScreen(
            controller = controller,
            modifier = modifier,
        )
    }
}

@Composable
fun SettingsTutorialScreen(
    controller: TutorialSegmentController,
    modifier: Modifier = Modifier,
    viewModel: SettingsTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentStep = controller.activeStepIndex?.let { SettingsTutorialStep.entries.getOrNull(it) }
    val currentController by rememberUpdatedState(controller)

    LaunchedEffect(currentStep) {
        viewModel.onIntent(SettingsTutorialIntent.StepChanged(currentStep))
    }

    LaunchedEffect(uiState.pendingAdvance) {
        if (uiState.pendingAdvance) {
            viewModel.onIntent(SettingsTutorialIntent.AdvanceConsumed)
            currentController.next()
        }
    }

    SettingsTutorialContent(
        uiState = uiState,
        controller = controller,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
internal fun SettingsTutorialContent(
    uiState: SettingsTutorialUiState,
    controller: TutorialSegmentController,
    onIntent: (SettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previousLabel = if (controller.canGoBack) {
        stringResource(CoreUiR.string.tutorial_action_previous)
    } else {
        null
    }

    TutorialSegmentScaffold(
        controller = controller,
        steps = SettingsTutorialStep.entries,
        tooltipContent = { step ->
            step.toTooltipContent(
                isFinalStep = controller.isFinalStep,
                progress = controller.progress,
                previousLabel = previousLabel,
            )
        },
        modifier = modifier,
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
    isFinalStep: Boolean,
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
        isFinalStep = isFinalStep,
    )
}
