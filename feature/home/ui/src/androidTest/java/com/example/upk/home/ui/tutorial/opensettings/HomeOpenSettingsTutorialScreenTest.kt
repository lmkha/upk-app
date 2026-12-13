package com.example.upk.home.ui.tutorial.opensettings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeHomeTutorialFlowController(
    initialStepIndex: Int? = 0,
    private val canGoBack: Boolean = false,
    private val isFinalStep: Boolean = true,
    private val progress: TutorialProgress? = null,
) : TutorialFlowController {

    private var currentStepIndex: Int? = initialStepIndex
    private var currentSession: TutorialSessionSnapshot = TutorialSessionSnapshot.Empty
    private val snapshot = MutableStateFlow(buildSnapshot())

    var nextCount = 0
    var previousCount = 0
    var skipCount = 0
    var exitFinishedCount = 0

    override fun observeSegment(segmentId: TutorialSegmentId): Flow<TutorialSegmentSnapshot> =
        snapshot.asStateFlow()

    override fun next(segmentId: TutorialSegmentId) {
        nextCount++
        currentStepIndex = null
        snapshot.value = buildSnapshot()
    }

    override fun previous(segmentId: TutorialSegmentId) {
        previousCount++
        currentStepIndex = null
        snapshot.value = buildSnapshot()
    }

    override fun skip(segmentId: TutorialSegmentId) {
        skipCount++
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
            currentGlobalStep = progress?.currentStep ?: 1,
            totalSteps = progress?.totalSteps ?: 1,
            canGoBack = step != null && canGoBack,
            isFinalStep = step != null && isFinalStep,
            session = currentSession,
        )
    }
}

@RunWith(AndroidJUnit4::class)
class HomeOpenSettingsTutorialScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(controller: FakeHomeTutorialFlowController) {
        val viewModel = HomeOpenSettingsTutorialViewModel(controller)
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalTutorialOverlayConfig provides TutorialOverlayConfig(
                        motion = TutorialMotionSpec.Instant,
                    ),
                ) {
                    HomeOpenSettingsTutorialScreen(viewModel = viewModel)
                }
            }
        }
    }

    @Test
    fun clickingDoneCallsNextAndCompletesExit() {
        val controller = FakeHomeTutorialFlowController(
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
        val controller = FakeHomeTutorialFlowController(isFinalStep = true)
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
        val controller = FakeHomeTutorialFlowController()
        setContent(controller)

        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.skipCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun clickingPreviousCallsPreviousWhenCanGoBackIsTrue() {
        val controller = FakeHomeTutorialFlowController(canGoBack = true)
        setContent(controller)

        composeRule.onNodeWithText("Previous").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.previousCount)
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun rendersProgressAndNextLabelWhenNotFinalStep() {
        val controller = FakeHomeTutorialFlowController(
            progress = TutorialProgress(currentStep = 2, totalSteps = 5),
            isFinalStep = false,
        )
        setContent(controller)

        composeRule.onNodeWithText("2 / 5").assertIsDisplayed()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }
}
