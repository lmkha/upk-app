package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.TutorialScrimEffect
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private enum class ScaffoldTestTargetKey : TutorialTargetKey {
    PRIMARY_ACTION,
}

private enum class ScaffoldTestStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    FIRST(ScaffoldTestTargetKey.PRIMARY_ACTION),
    SECOND(ScaffoldTestTargetKey.PRIMARY_ACTION),
}

private class FakeScaffoldSegmentController(
    initialStepIndex: Int? = 0,
    canGoBack: Boolean = false,
) : TutorialSegmentController {
    override var activeStepIndex by mutableStateOf(initialStepIndex)
    override var progress: TutorialProgress? by mutableStateOf(null)
    override var canGoBack by mutableStateOf(canGoBack)
    override var isFinalStep by mutableStateOf(false)
    override var session: TutorialSessionSnapshot by mutableStateOf(TutorialSessionSnapshot.Empty)

    var nextCount = 0
    var previousCount = 0
    var skipCount = 0
    var exitFinishedCount = 0

    override fun next() {
        nextCount++
    }

    override fun previous() {
        previousCount++
    }

    override fun skip() {
        skipCount++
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
class TutorialSegmentScaffoldTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rendersContentSpotlightAndForwardsNextAndDismissClicks() {
        var nextClicks = 0
        var dismissClicks = 0

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentScaffold(
                    currentStep = ScaffoldTestStep.FIRST,
                    tooltipContent = { step ->
                        TutorialTooltipContent(
                            title = "Step ${step.ordinal + 1}",
                            description = "Tap Primary to continue.",
                            nextLabel = "Next",
                        )
                    },
                    onNextClick = { nextClicks++ },
                    onDismissClick = { dismissClicks++ },
                    overlayConfig = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier.tutorialTarget(ScaffoldTestTargetKey.PRIMARY_ACTION),
                        ) {
                            Text("Primary")
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Step 1").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, nextClicks)
            assertEquals(1, dismissClicks)
        }
    }

    @Test
    fun hidesPreviousWhenCanGoBackIsFalseAndInvokesWhenTrue() {
        var canGoBack by mutableStateOf(false)
        var previousClicks = 0

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentScaffold(
                    currentStep = ScaffoldTestStep.FIRST,
                    tooltipContent = {
                        TutorialTooltipContent(
                            title = "Step 1",
                            description = "Description",
                            nextLabel = "Next",
                            previousLabel = if (canGoBack) "Previous" else null,
                        )
                    },
                    onNextClick = {},
                    onDismissClick = {},
                    canGoBack = canGoBack,
                    onPreviousClick = { previousClicks++ },
                    overlayConfig = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                ) {
                    Button(
                        onClick = {},
                        modifier = Modifier.tutorialTarget(ScaffoldTestTargetKey.PRIMARY_ACTION),
                    ) {
                        Text("Primary")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Previous").assertDoesNotExist()

        canGoBack = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Previous").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(1, previousClicks)
        }
    }

    @Test
    fun controllerOverloadWiresStepMappingAndNavigationActions() {
        val controller = FakeScaffoldSegmentController(
            initialStepIndex = 0,
            canGoBack = true,
        )

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentScaffold(
                    controller = controller,
                    steps = ScaffoldTestStep.entries,
                    tooltipContent = { step ->
                        TutorialTooltipContent(
                            title = "Step ${step.ordinal + 1}",
                            description = "Tap Primary to continue.",
                            nextLabel = "Next",
                            previousLabel = if (controller.canGoBack) "Previous" else null,
                        )
                    },
                    overlayConfig = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                ) {
                    Button(
                        onClick = {},
                        modifier = Modifier.tutorialTarget(ScaffoldTestTargetKey.PRIMARY_ACTION),
                    ) {
                        Text("Primary")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Step 1").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Previous").performClick()
        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        composeRule.runOnIdle {
            assertEquals(1, controller.nextCount)
            assertEquals(1, controller.previousCount)
            assertEquals(1, controller.skipCount)
        }

        controller.activeStepIndex = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Step 2").assertIsDisplayed()

        controller.activeStepIndex = null
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(1, controller.exitFinishedCount)
        }
    }

    @Test
    fun forwardsOnRequestScrollToTargetWhenTargetIsNotComposed() {
        val requestedSteps = mutableListOf<ScaffoldTestStep>()

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentScaffold(
                    currentStep = ScaffoldTestStep.FIRST,
                    tooltipContent = {
                        TutorialTooltipContent(
                            title = "Step 1",
                            description = "Missing target",
                        )
                    },
                    onNextClick = {},
                    onDismissClick = {},
                    onRequestScrollToTarget = { requestedSteps.add(it) },
                    overlayConfig = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                ) {
                    Text("No target attached")
                }
            }
        }

        composeRule.runOnIdle {
            assertEquals(listOf(ScaffoldTestStep.FIRST), requestedSteps)
        }
    }

    @Test
    fun delaysExitCallbackUntilExitRevealAnimationCompletes() {
        var currentStep by mutableStateOf<ScaffoldTestStep?>(ScaffoldTestStep.FIRST)
        var exitFinishedCount = 0
        composeRule.mainClock.autoAdvance = false

        try {
            composeRule.setContent {
                MaterialTheme {
                    TutorialSegmentScaffold(
                        currentStep = currentStep,
                        tooltipContent = {
                            TutorialTooltipContent(
                                title = "Step 1",
                                description = "Tap Primary to continue.",
                                nextLabel = "Next",
                            )
                        },
                        onNextClick = {},
                        onDismissClick = {},
                        overlayConfig = TutorialOverlayConfig(
                            motion = TutorialMotionSpec(
                                settleDelayMs = 0L,
                                enterDurationMs = 0,
                                exitDurationMs = DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS,
                            ),
                        ),
                        onExitAnimationFinished = { exitFinishedCount++ },
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier.tutorialTarget(ScaffoldTestTargetKey.PRIMARY_ACTION),
                        ) {
                            Text("Primary")
                        }
                    }
                }
            }

            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Step 1").assertIsDisplayed()

            currentStep = null
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(50L)

            assertEquals(0, exitFinishedCount)

            composeRule.mainClock.advanceTimeBy(DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS.toLong())
            composeRule.waitForIdle()

            assertEquals(1, exitFinishedCount)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun consumesLocalTutorialOverlayConfigByDefault() {
        var scrimDrawCount = 0
        val providedConfig = TutorialOverlayConfig(
            scrimEffect = TutorialScrimEffect { _, _, _, _ ->
                scrimDrawCount++
            },
            motion = TutorialMotionSpec.Instant,
        )

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalTutorialOverlayConfig provides providedConfig) {
                    TutorialSegmentScaffold(
                        currentStep = ScaffoldTestStep.FIRST,
                        tooltipContent = {
                            TutorialTooltipContent(
                                title = "Step 1",
                                description = "Uses local config",
                            )
                        },
                        onNextClick = {},
                        onDismissClick = {},
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier.tutorialTarget(ScaffoldTestTargetKey.PRIMARY_ACTION),
                        ) {
                            Text("Primary")
                        }
                    }
                }
            }
        }

        composeRule.runOnIdle {
            assertTrue(scrimDrawCount > 0)
        }
    }
}
