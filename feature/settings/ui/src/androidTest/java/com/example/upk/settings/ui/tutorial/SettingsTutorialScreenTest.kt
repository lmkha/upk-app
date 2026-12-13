package com.example.upk.settings.ui.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeSettingsTutorialSegmentController(
    initialStepIndex: Int? = 0,
    private val totalSteps: Int = SettingsTutorialStep.entries.size,
    private val canGoBackToPreviousSegment: Boolean = false,
    private val isFinalSegment: Boolean = false,
) : TutorialSegmentController {
    override var activeStepIndex: Int? by mutableStateOf(initialStepIndex)
    override var session: TutorialSessionSnapshot by mutableStateOf(TutorialSessionSnapshot.Empty)

    var completedCount = 0
    var skippedCount = 0
    var exitFinishedCount = 0

    override val progress: TutorialProgress?
        get() = activeStepIndex?.let { step ->
            TutorialProgress(currentStep = step + 1, totalSteps = totalSteps)
        }

    override val canGoBack: Boolean
        get() = activeStepIndex?.let { it > 0 || canGoBackToPreviousSegment } ?: false

    override val isFinalStep: Boolean
        get() = isFinalSegment && activeStepIndex == SettingsTutorialStep.entries.lastIndex

    override fun next() {
        val current = activeStepIndex ?: return
        if (current < SettingsTutorialStep.entries.lastIndex) {
            activeStepIndex = current + 1
        } else {
            completedCount++
            activeStepIndex = null
        }
    }

    override fun previous() {
        val current = activeStepIndex ?: return
        if (current > 0) {
            activeStepIndex = current - 1
        } else if (canGoBackToPreviousSegment) {
            activeStepIndex = null
        }
    }

    override fun skip() {
        skippedCount++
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
class SettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(controller: FakeSettingsTutorialSegmentController) {
        val viewModel = SettingsTutorialViewModel()
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalTutorialOverlayConfig provides TutorialOverlayConfig(
                        motion = TutorialMotionSpec.Instant,
                    ),
                ) {
                    SettingsTutorialScreen(
                        controller = controller,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    @Test
    fun completingFourStepsFinishesSegmentAndExitAnimation() {
        val controller = FakeSettingsTutorialSegmentController()
        setContent(controller)

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Match your device").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("Back").performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.completedCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun selectingOffStepThemePreviewsWithoutAdvancingStep() {
        val controller = FakeSettingsTutorialSegmentController()
        setContent(controller)

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("System").assertIsSelected()

        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Light").assertIsSelected()

        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").assertIsSelected()
    }

    @Test
    fun clickingPreviousMovesBackToPreviousStepAndRestoresSampleTheme() {
        val controller = FakeSettingsTutorialSegmentController()
        setContent(controller)

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        composeRule.onNodeWithText("Try Light mode").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").assertIsSelected()
        composeRule.onNodeWithText("Previous").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithText("System").assertIsSelected()
    }

    @Test
    fun clickingCloseInvokesSkipAndFinishesExit() {
        val controller = FakeSettingsTutorialSegmentController()
        setContent(controller)

        composeRule.onNodeWithText("Try Dark mode").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.skippedCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun finalStepDisplaysProgressAndDoneLabelWhenIsFinalSegmentIsTrue() {
        val controller = FakeSettingsTutorialSegmentController(
            initialStepIndex = SettingsTutorialStep.TAP_BACK.ordinal,
            isFinalSegment = true,
        )
        setContent(controller)

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("4 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Done").assertIsDisplayed()
        composeRule.runOnIdle {
            assertTrue(controller.canGoBack)
        }
    }
}
