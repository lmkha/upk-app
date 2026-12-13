package com.example.upk.settings.ui.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.domain.tutorial.TutorialFlowController
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeSettingsTutorialFlowController(
    initialStepIndex: Int? = 0,
    private val totalSteps: Int = SettingsTutorialStep.entries.size,
    private val canGoBackToPreviousSegment: Boolean = false,
    private val isFinalSegment: Boolean = false,
) : TutorialFlowController {

    private var currentStepIndex: Int? = initialStepIndex
    private var currentSession: TutorialSessionSnapshot = TutorialSessionSnapshot.Empty
    private val snapshot = MutableStateFlow(buildSnapshot())

    var completedCount = 0
    var skippedCount = 0
    var exitFinishedCount = 0

    override fun observeSegment(segmentId: TutorialSegmentId): Flow<TutorialSegmentSnapshot> =
        snapshot.asStateFlow()

    override fun next(segmentId: TutorialSegmentId) {
        val current = currentStepIndex ?: return
        if (current < SettingsTutorialStep.entries.lastIndex) {
            currentStepIndex = current + 1
        } else {
            completedCount++
            currentStepIndex = null
        }
        snapshot.value = buildSnapshot()
    }

    override fun previous(segmentId: TutorialSegmentId) {
        val current = currentStepIndex ?: return
        if (current > 0) {
            currentStepIndex = current - 1
        } else if (canGoBackToPreviousSegment) {
            currentStepIndex = null
        }
        snapshot.value = buildSnapshot()
    }

    override fun skip(segmentId: TutorialSegmentId) {
        skippedCount++
        currentStepIndex = null
        snapshot.value = buildSnapshot()
    }

    override fun onExitAnimationFinished(segmentId: TutorialSegmentId) {
        exitFinishedCount++
    }

    override fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    ) {
        currentSession = currentSession.withValue(key, value)
        snapshot.value = buildSnapshot()
    }

    override fun clearSession(key: TutorialSessionKey<*>) {
        currentSession = currentSession.withoutValue(key)
        snapshot.value = buildSnapshot()
    }

    private fun buildSnapshot(): TutorialSegmentSnapshot {
        val step = currentStepIndex
        return TutorialSegmentSnapshot(
            activeStepIndex = step,
            currentGlobalStep = ((step ?: 0) + 1).coerceIn(1, totalSteps),
            totalSteps = totalSteps,
            canGoBack = step != null && (step > 0 || canGoBackToPreviousSegment),
            isFinalStep = isFinalSegment && step == SettingsTutorialStep.entries.lastIndex,
            session = currentSession,
        )
    }
}

@RunWith(AndroidJUnit4::class)
class SettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(controller: FakeSettingsTutorialFlowController) {
        val viewModel = SettingsTutorialViewModel(controller)
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalTutorialOverlayConfig provides TutorialOverlayConfig(
                        motion = TutorialMotionSpec.Instant,
                    ),
                ) {
                    SettingsTutorialScreen(viewModel = viewModel)
                }
            }
        }
    }

    @Test
    fun completingFourStepsFinishesSegmentAndExitAnimation() {
        val controller = FakeSettingsTutorialFlowController()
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
        val controller = FakeSettingsTutorialFlowController()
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
        val controller = FakeSettingsTutorialFlowController()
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
        val controller = FakeSettingsTutorialFlowController()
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
        val controller = FakeSettingsTutorialFlowController(
            initialStepIndex = SettingsTutorialStep.TAP_BACK.ordinal,
            isFinalSegment = true,
        )
        setContent(controller)

        composeRule.onNodeWithText("Return to Home").assertIsDisplayed()
        composeRule.onNodeWithText("4 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("Done").assertIsDisplayed()
    }
}
