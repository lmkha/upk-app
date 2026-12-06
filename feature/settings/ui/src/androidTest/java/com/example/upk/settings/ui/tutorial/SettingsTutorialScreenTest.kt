package com.example.upk.settings.ui.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.settings.ui.FakeTutorialRepository
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var tutorialRepository: FakeTutorialRepository

    @Before
    fun setUp() {
        tutorialRepository = FakeTutorialRepository()
    }

    private fun setContent(
        onContinueToHome: () -> Unit = {},
        onSkipped: () -> Unit = {},
    ) {
        val viewModel = SettingsTutorialViewModel(
            completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        )
        composeRule.setContent {
            MaterialTheme {
                SettingsTutorialScreen(
                    onContinueToHome = onContinueToHome,
                    onSkipped = onSkipped,
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun completingFourStepsInvokesOnContinueToHomeWithoutPersistingYet() {
        var continueCount = 0
        setContent(onContinueToHome = { continueCount++ })

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Match your device").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("Back").performClick()

        composeRule.runOnIdle {
            assertEquals(1, continueCount)
            assertEquals(0, tutorialRepository.markCompletedCallCount)
        }
    }

    @Test
    fun clickingCloseSkipsTutorialAndPersistsCompletion() {
        var skippedCount = 0
        setContent(onSkipped = { skippedCount++ })

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, skippedCount)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        }
    }
}
