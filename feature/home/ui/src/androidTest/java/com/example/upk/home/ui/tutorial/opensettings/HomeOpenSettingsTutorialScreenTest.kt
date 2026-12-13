package com.example.upk.home.ui.tutorial.opensettings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeOpenSettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(
        startAtLastStep: Boolean = false,
        canGoBackToPreviousSegment: Boolean = false,
        progress: TutorialProgress? = null,
        isFinalSegment: Boolean = true,
        onSegmentCompleted: () -> Unit = {},
        onSkipped: () -> Unit = {},
        onPreviousSegment: () -> Unit = {},
        onStepChanged: (Int) -> Unit = {},
    ) {
        val viewModel = HomeOpenSettingsTutorialViewModel(
            startAtLastStep = startAtLastStep,
            canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        )
        composeRule.setContent {
            MaterialTheme {
                HomeOpenSettingsTutorialScreen(
                    onSegmentCompleted = onSegmentCompleted,
                    onSkipped = onSkipped,
                    progress = progress,
                    isFinalSegment = isFinalSegment,
                    canGoBackToPreviousSegment = canGoBackToPreviousSegment,
                    startAtLastStep = startAtLastStep,
                    onPreviousSegment = onPreviousSegment,
                    onStepChanged = onStepChanged,
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun clickingDoneInvokesOnSegmentCompletedAndReportsStep() {
        var completedCount = 0
        val reportedSteps = mutableListOf<Int>()
        setContent(
            onSegmentCompleted = { completedCount++ },
            onStepChanged = { reportedSteps.add(it) },
        )

        composeRule.onNodeWithText("Done").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(1, completedCount)
            assertEquals(listOf(0), reportedSteps)
        }
    }

    @Test
    fun clickingOpenSettingsButtonInvokesOnSegmentCompleted() {
        var completedCount = 0
        setContent(onSegmentCompleted = { completedCount++ })

        composeRule.onNode(hasText("Open Settings") and hasClickAction())
            .assertIsDisplayed()
            .performClick()

        composeRule.runOnIdle {
            assertEquals(1, completedCount)
        }
    }

    @Test
    fun clickingCloseInvokesOnSkipped() {
        var skippedCount = 0
        setContent(onSkipped = { skippedCount++ })

        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, skippedCount)
        }
    }

    @Test
    fun clickingPreviousInvokesOnPreviousSegmentWhenEnabled() {
        var previousCount = 0
        setContent(
            canGoBackToPreviousSegment = true,
            onPreviousSegment = { previousCount++ },
        )

        composeRule.onNodeWithText("Previous").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(1, previousCount)
        }
    }

    @Test
    fun rendersProgressAndNextLabelWhenNotFinalSegment() {
        setContent(
            progress = TutorialProgress(currentStep = 2, totalSteps = 5),
            isFinalSegment = false,
        )

        composeRule.onNodeWithText("2 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }
}
