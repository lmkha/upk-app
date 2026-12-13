package com.example.upk.settings.ui.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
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
class SettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(
        startAtLastStep: Boolean = false,
        canGoBackToPreviousSegment: Boolean = false,
        progress: TutorialProgress? = null,
        isFinalSegment: Boolean = false,
        onSegmentCompleted: () -> Unit = {},
        onSkipped: () -> Unit = {},
        onPreviousSegment: () -> Unit = {},
        onStepChanged: (Int) -> Unit = {},
    ) {
        val viewModel = SettingsTutorialViewModel(
            startAtLastStep = startAtLastStep,
            canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        )
        composeRule.setContent {
            MaterialTheme {
                SettingsTutorialScreen(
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
    fun completingFourStepsInvokesOnSegmentCompleted() {
        var completedCount = 0
        val reportedSteps = mutableListOf<Int>()
        setContent(
            onSegmentCompleted = { completedCount++ },
            onStepChanged = { reportedSteps.add(it) },
        )

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Match your device").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("Back").performClick()

        composeRule.runOnIdle {
            assertEquals(1, completedCount)
            assertEquals(listOf(0, 1, 2, 3), reportedSteps)
        }
    }

    @Test
    fun clickingPreviousMovesBackToPreviousStep() {
        setContent()

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Previous").assertIsDisplayed()
        composeRule.onNodeWithText("Previous").performClick()

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
    }

    @Test
    fun clickingCloseInvokesOnSkipped() {
        var skippedCount = 0
        setContent(onSkipped = { skippedCount++ })

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, skippedCount)
        }
    }

    @Test
    fun finalStepDisplaysProgressAndDoneLabelWhenIsFinalSegmentIsTrue() {
        setContent(
            startAtLastStep = true,
            progress = TutorialProgress(currentStep = 4, totalSteps = 4),
            isFinalSegment = true,
        )

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("4 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Done").assertIsDisplayed()
    }
}
