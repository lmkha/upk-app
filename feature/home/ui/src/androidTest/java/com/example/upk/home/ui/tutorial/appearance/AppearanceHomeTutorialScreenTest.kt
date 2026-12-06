package com.example.upk.home.ui.tutorial.appearance

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.home.ui.FakeTutorialRepository
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppearanceHomeTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var tutorialRepository: FakeTutorialRepository

    @Before
    fun setUp() {
        tutorialRepository = FakeTutorialRepository()
    }

    private fun setContent(onFinished: () -> Unit = {}) {
        val viewModel = AppearanceHomeTutorialViewModel(
            completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
        )
        composeRule.setContent {
            MaterialTheme {
                AppearanceHomeTutorialScreen(
                    onFinished = onFinished,
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun clickingDoneFinishesTutorialAndPersistsCompletion() {
        var finishedCount = 0
        setContent(onFinished = { finishedCount++ })

        composeRule.onNodeWithText("Done").assertIsDisplayed().performClick()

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

        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, finishedCount)
            assertEquals(1, tutorialRepository.markCompletedCallCount)
            assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        }
    }
}
