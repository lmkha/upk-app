package com.example.upk.home.ui.tutorial.opensettings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.TutorialSegmentController
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeHomeTutorialSegmentController(
    initialStepIndex: Int? = 0,
    canGoBack: Boolean = false,
    isFinalStep: Boolean = true,
    progress: TutorialProgress? = null,
) : TutorialSegmentController {
    override var activeStepIndex by mutableStateOf(initialStepIndex)
    override var progress: TutorialProgress? by mutableStateOf(progress)
    override var canGoBack by mutableStateOf(canGoBack)
    override var isFinalStep by mutableStateOf(isFinalStep)
    override var session: TutorialSessionSnapshot by mutableStateOf(TutorialSessionSnapshot.Empty)

    var nextCount = 0
    var previousCount = 0
    var skipCount = 0
    var exitFinishedCount = 0

    override fun next() {
        nextCount++
        activeStepIndex = null
    }

    override fun previous() {
        previousCount++
        activeStepIndex = null
    }

    override fun skip() {
        skipCount++
        activeStepIndex = null
    }

    override fun onExitAnimationFinished() {
        exitFinishedCount++
    }

    override fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    ) {
        session = session.withValue(key, value)
    }

    override fun clearSession(key: TutorialSessionKey<*>) {
        session = session.withoutValue(key)
    }
}

@RunWith(AndroidJUnit4::class)
class HomeOpenSettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(controller: FakeHomeTutorialSegmentController) {
        val viewModel = HomeOpenSettingsTutorialViewModel()
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalTutorialOverlayConfig provides TutorialOverlayConfig(
                        motion = TutorialMotionSpec.Instant,
                    ),
                ) {
                    HomeOpenSettingsTutorialScreen(
                        controller = controller,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    @Test
    fun clickingDoneCallsNextAndCompletesExit() {
        val controller = FakeHomeTutorialSegmentController(
            isFinalStep = true,
            progress = TutorialProgress(currentStep = 1, totalSteps = 1),
        )
        setContent(controller)

        composeRule.onNodeWithText("Done").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.nextCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun clickingOpenSettingsButtonCallsNextAndCompletesExit() {
        val controller = FakeHomeTutorialSegmentController(isFinalStep = true)
        setContent(controller)

        composeRule.onNode(hasText("Open Settings") and hasClickAction())
            .assertIsDisplayed()
            .performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.nextCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun clickingCloseCallsSkipAndCompletesExit() {
        val controller = FakeHomeTutorialSegmentController()
        setContent(controller)

        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.skipCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun clickingPreviousCallsPreviousWhenCanGoBackIsTrue() {
        val controller = FakeHomeTutorialSegmentController(canGoBack = true)
        setContent(controller)

        composeRule.onNodeWithText("Previous").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.previousCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun rendersProgressAndNextLabelWhenNotFinalStep() {
        val controller = FakeHomeTutorialSegmentController(
            progress = TutorialProgress(currentStep = 2, totalSteps = 5),
            isFinalStep = false,
        )
        setContent(controller)

        composeRule.onNodeWithText("2 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }
}
