package com.example.upk.home.ui.tutorial.opensettings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.ui.R as CoreUiR
import com.example.upk.core.ui.tutorial.TutorialSegmentEntry
import com.example.upk.core.ui.tutorial.TutorialSegmentScaffold
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import com.example.upk.home.ui.HomeContent

object HomeOpenSettingsTutorialSegment : TutorialSegmentEntry {
    override val id: TutorialSegmentId = TutorialSegmentId("home_open_settings")
    override val stepCount: Int = HomeOpenSettingsTutorialStep.entries.size

    @Composable
    override fun Content(modifier: Modifier) {
        HomeOpenSettingsTutorialScreen(modifier = modifier)
    }
}

@Composable
fun HomeOpenSettingsTutorialScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeOpenSettingsTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeOpenSettingsTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
internal fun HomeOpenSettingsTutorialContent(
    uiState: HomeOpenSettingsTutorialUiState,
    onIntent: (HomeOpenSettingsTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previousLabel = if (uiState.canGoBack) {
        stringResource(CoreUiR.string.tutorial_action_previous)
    } else {
        null
    }

    TutorialSegmentScaffold(
        currentStep = uiState.activeStep,
        tooltipContent = { step ->
            step.toTooltipContent(
                isFinalStep = uiState.isFinalStep,
                progress = uiState.progress,
                previousLabel = previousLabel,
            )
        },
        onNextClick = { onIntent(HomeOpenSettingsTutorialIntent.NextClicked) },
        onDismissClick = { onIntent(HomeOpenSettingsTutorialIntent.SkipClicked) },
        canGoBack = uiState.canGoBack,
        onPreviousClick = { onIntent(HomeOpenSettingsTutorialIntent.PreviousClicked) },
        onExitAnimationFinished = { onIntent(HomeOpenSettingsTutorialIntent.ExitAnimationFinished) },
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
