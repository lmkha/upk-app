package com.example.upk.settings.ui.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    private fun setContent(onFinished: () -> Unit = {}) {
        val viewModel = SettingsTutorialViewModel(
            completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        )
        composeRule.setContent {
            MaterialTheme {
                SettingsTutorialScreen(
                    onFinished = onFinished,
                    viewModel = viewModel,
                    homeContent = { openSettingsModifier, onOpenSettingsClick ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Button(
                                onClick = onOpenSettingsClick,
                                modifier = openSettingsModifier,
                            ) {
                                Text("Open Settings")
                            }
                        }
                    },
                )
            }
        }
    }

    @Test
    fun showsFirstStepTooltipAndAdvancesThroughAllFiveSteps() {
        var finishedCount = 0
        setContent(onFinished = { finishedCount++ })

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Match your device").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("Back").performClick()

        composeRule.onNodeWithText("Open Settings again").assertIsDisplayed()
        composeRule.onNodeWithText("Open Settings").performClick()

        composeRule.runOnIdle {
            assertEquals(1, finishedCount)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        }
    }

    @Test
    fun clickingCloseSkipsTutorialAndPersistsCompletion() {
        var finishedCount = 0
        setContent(onFinished = { finishedCount++ })

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, finishedCount)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        }
    }
}
