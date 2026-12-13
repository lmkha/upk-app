package com.example.upk.home.ui.tutorial.opensettings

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
import com.example.upk.home.ui.HomeContent

object HomeOpenSettingsTutorialSegment : TutorialSegmentEntry {
    override val stepCount: Int = HomeOpenSettingsTutorialStep.entries.size

    @Composable
    override fun Content(
        controller: TutorialSegmentController,
        modifier: Modifier,
    ) {
        HomeOpenSettingsTutorialScreen(
            controller = controller,
            modifier = modifier,
        )
    }
}

@Composable
fun HomeOpenSettingsTutorialScreen(
    controller: TutorialSegmentController,
    modifier: Modifier = Modifier,
    viewModel: HomeOpenSettingsTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentStep = controller.activeStepIndex?.let { HomeOpenSettingsTutorialStep.entries.getOrNull(it) }
    val currentController by rememberUpdatedState(controller)

    LaunchedEffect(currentStep) {
        viewModel.onIntent(HomeOpenSettingsTutorialIntent.StepChanged(currentStep))
    }

    LaunchedEffect(uiState.pendingAdvance) {
        if (uiState.pendingAdvance) {
            viewModel.onIntent(HomeOpenSettingsTutorialIntent.AdvanceConsumed)
            currentController.next()
        }
    }

    HomeOpenSettingsTutorialContent(
        controller = controller,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
internal fun HomeOpenSettingsTutorialContent(
    controller: TutorialSegmentController,
    onIntent: (HomeOpenSettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previousLabel = if (controller.canGoBack) {
        stringResource(CoreUiR.string.tutorial_action_previous)
    } else {
        null
    }

    TutorialSegmentScaffold(
        controller = controller,
        steps = HomeOpenSettingsTutorialStep.entries,
        tooltipContent = { step ->
            step.toTooltipContent(
                isFinalStep = controller.isFinalStep,
                progress = controller.progress,
                previousLabel = previousLabel,
            )
        },
        modifier = modifier,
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
    isFinalStep: Boolean,
    progress: TutorialProgress?,
    previousLabel: String?,
): TutorialTooltipContent = when (this) {
    HomeOpenSettingsTutorialStep.OPEN_SETTINGS -> TutorialTooltipContent(
        title = "Open Settings",
        description = "Tap Open Settings anytime to adjust your preferences.",
        previousLabel = previousLabel,
        progress = progress,
        isFinalStep = isFinalStep,
    )
}
