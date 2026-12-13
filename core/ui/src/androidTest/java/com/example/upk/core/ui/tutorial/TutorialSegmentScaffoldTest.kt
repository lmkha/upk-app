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
import com.example.upk.core.domain.tutorial.TutorialSegmentExit
import com.example.upk.core.domain.tutorial.TutorialSegmentStep
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.TutorialScrimEffect
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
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
    fun dispatchesOnStepChangedWhenStepIndexChanges() {
        var currentStep by mutableStateOf(ScaffoldTestStep.FIRST)
        val reportedSteps = mutableListOf<Int>()

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentScaffold(
                    currentStep = currentStep,
                    tooltipContent = { step ->
                        TutorialTooltipContent(
                            title = "Step ${step.ordinal + 1}",
                            description = "Description",
                            nextLabel = "Next",
                        )
                    },
                    onNextClick = {},
                    onDismissClick = {},
                    currentStepIndex = currentStep.ordinal,
                    onStepChanged = { reportedSteps.add(it) },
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

        composeRule.runOnIdle {
            assertEquals(listOf(0), reportedSteps)
        }

        currentStep = ScaffoldTestStep.SECOND
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(listOf(0, 1), reportedSteps)
        }
    }

    @Test
    fun dispatchesExitCallbacksForCompletedSkippedAndPrevious() {
        var exit by mutableStateOf<TutorialSegmentExit?>(null)
        var completedCount = 0
        var skippedCount = 0
        var previousSegmentCount = 0

        composeRule.setContent {
            MaterialTheme {
                TutorialSegmentEffects(
                    exit = exit,
                    currentStepIndex = if (exit == null) 0 else null,
                    onSegmentCompleted = { completedCount++ },
                    onSkipped = { skippedCount++ },
                    onPreviousSegment = { previousSegmentCount++ },
                )
            }
        }

        exit = TutorialSegmentExit.COMPLETED
        composeRule.waitForIdle()

        exit = TutorialSegmentExit.SKIPPED
        composeRule.waitForIdle()

        exit = TutorialSegmentExit.PREVIOUS
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(1, completedCount)
            assertEquals(1, skippedCount)
            assertEquals(1, previousSegmentCount)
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
        var exit by mutableStateOf<TutorialSegmentExit?>(null)
        var completedCount = 0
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
                        exit = exit,
                        onSegmentCompleted = { completedCount++ },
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
            exit = TutorialSegmentExit.COMPLETED
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(50L)

            assertEquals(0, completedCount)

            composeRule.mainClock.advanceTimeBy(DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS.toLong())
            composeRule.waitForIdle()

            assertEquals(1, completedCount)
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
