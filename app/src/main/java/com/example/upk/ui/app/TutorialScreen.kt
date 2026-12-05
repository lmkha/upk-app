package com.example.upk.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.upk.core.ui.tutorial.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.TutorialOverlay
import com.example.upk.core.ui.tutorial.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.rememberTutorialOverlayState
import com.example.upk.core.ui.tutorial.tutorialTarget
import com.example.upk.ui.theme.TutorialBlue
import com.example.upk.ui.theme.TutorialGreen
import com.example.upk.ui.theme.TutorialOrange
import com.example.upk.ui.theme.TutorialRed
import com.example.upk.ui.theme.UPKTheme

@Composable
fun TutorialScreen(
    modifier: Modifier = Modifier,
    viewModel: TutorialScreenViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overlayState = rememberTutorialOverlayState()

    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            TutorialScreenContent(
                uiState = uiState.demoState,
                showReplayButton = uiState.currentStep == null,
                onIntent = { demoIntent ->
                    viewModel.onIntent(TutorialScreenIntent.DemoAction(demoIntent))
                },
                modifier = Modifier.fillMaxSize(),
            )

            val step = uiState.currentStep
            TutorialOverlay(
                stepKey = step,
                targetBoundsInWindow = step?.let { overlayState.boundsFor(it.targetKey) },
                content = step?.toTooltipContent(),
                onNextClick = { viewModel.onIntent(TutorialScreenIntent.NextClicked) },
                onDismissClick = { viewModel.onIntent(TutorialScreenIntent.SkipClicked) },
            )
        }
    }
}

@Composable
fun TutorialScreenContent(
    uiState: ColorDemoUiState,
    showReplayButton: Boolean,
    onIntent: (ColorDemoIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        ColorOptionBox(
            label = DemoColor.ORANGE.label,
            color = TutorialOrange,
            onClick = { onIntent(ColorDemoIntent.ColorSelected(DemoColor.ORANGE)) },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .tutorialTarget(ColorTutorialTarget.ORANGE_BUTTON),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Value: ${uiState.selectedValue}",
                style = MaterialTheme.typography.headlineMedium,
            )

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorOptionBox(
                    label = DemoColor.GREEN.label,
                    color = TutorialGreen,
                    onClick = { onIntent(ColorDemoIntent.ColorSelected(DemoColor.GREEN)) },
                    modifier = Modifier.tutorialTarget(ColorTutorialTarget.GREEN_BUTTON),
                )
                ColorOptionBox(
                    label = DemoColor.RED.label,
                    color = TutorialRed,
                    onClick = { onIntent(ColorDemoIntent.ColorSelected(DemoColor.RED)) },
                    modifier = Modifier.tutorialTarget(ColorTutorialTarget.RED_BUTTON),
                )
                ColorOptionBox(
                    label = DemoColor.BLUE.label,
                    color = TutorialBlue,
                    onClick = { onIntent(ColorDemoIntent.ColorSelected(DemoColor.BLUE)) },
                    modifier = Modifier.tutorialTarget(ColorTutorialTarget.BLUE_BUTTON),
                )
            }

            if (showReplayButton) {
                Spacer(modifier = Modifier.height(32.dp))
                Button(
                    onClick = { onIntent(ColorDemoIntent.ReplayTutorialClicked) },
                ) {
                    Text(text = "Replay Tutorial")
                }
            }
        }
    }
}

@Composable
private fun ColorOptionBox(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

private fun ColorTutorialStep.toTooltipContent(): TutorialTooltipContent = when (this) {
    ColorTutorialStep.TAP_GREEN -> TutorialTooltipContent(
        title = "Step 1: Green",
        description = "Tap the green box to change the value above to Green.",
        nextLabel = "Next",
    )
    ColorTutorialStep.TAP_RED -> TutorialTooltipContent(
        title = "Step 2: Red",
        description = "Tap the red box to change the value above to Red.",
        nextLabel = "Next",
    )
    ColorTutorialStep.TAP_BLUE -> TutorialTooltipContent(
        title = "Step 3: Blue",
        description = "Tap the blue box to change the value above to Blue.",
        nextLabel = "Next",
    )
    ColorTutorialStep.TAP_ORANGE -> TutorialTooltipContent(
        title = "Step 4: Orange",
        description = "Tap the orange box in the top-left corner to finish.",
        nextLabel = "Done",
    )
}

@Preview(showBackground = true)
@Composable
private fun TutorialScreenContentPreview() {
    UPKTheme {
        TutorialScreenContent(
            uiState = ColorDemoUiState(selectedValue = "Green"),
            showReplayButton = true,
            onIntent = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
