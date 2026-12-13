package com.example.upk.core.ui.tutorial

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_REVEAL_DURATION_MS
import com.example.upk.core.ui.tutorial.effect.DEFAULT_TUTORIAL_SETTLE_DELAY_MS
import com.example.upk.core.ui.tutorial.effect.TutorialScrimEffect
import com.example.upk.core.ui.tutorial.effect.TutorialTapHintEffect
import com.example.upk.core.ui.tutorial.model.TutorialBackBehavior
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import com.example.upk.core.ui.tutorial.state.LocalTutorialOverlayState
import com.example.upk.core.ui.tutorial.state.rememberTutorialOverlayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private enum class TestTargetKey : TutorialTargetKey {
    PRIMARY_ACTION,
}

@RunWith(AndroidJUnit4::class)
class TutorialOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `overlay renders tooltip title description and next button when target is registered`() {
        setTutorialContent()

        composeRule.onNodeWithText("Tap primary action").assertIsDisplayed()
        composeRule.onNodeWithText("Use this button to start playback.").assertIsDisplayed()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test
    fun `clicking next button invokes onNextClick`() {
        var nextClicks = 0
        setTutorialContent(onNextClick = { nextClicks++ })

        composeRule.onNodeWithText("Next").performClick()

        assertEquals(1, nextClicks)
    }

    @Test
    fun `clicking close button invokes onDismissClick`() {
        var dismissClicks = 0
        setTutorialContent(onDismissClick = { dismissClicks++ })

        composeRule.onNodeWithContentDescription("Close tutorial").performClick()

        assertEquals(1, dismissClicks)
    }

    @Test
    fun `touch inside spotlight cutout reaches target while touch outside cutout is blocked`() {
        var targetClicks = 0
        var outsideClicks = 0
        setTutorialContent(
            onTargetClick = { targetClicks++ },
            onOutsideClick = { outsideClicks++ },
        )

        composeRule.onNodeWithText("Primary").performClick()
        composeRule.onNodeWithText("Outside").performClick()

        assertEquals(1, targetClicks)
        assertEquals(0, outsideClicks)
    }

    @Test
    fun `onDisplayed is invoked once target bounds settle`() {
        var displayedCount = 0
        setTutorialContent(onDisplayed = { displayedCount++ })

        composeRule.waitForIdle()

        assertEquals(1, displayedCount)
    }

    @Test
    fun `overlay renders step progress when progress is provided`() {
        setTutorialContent(
            progress = TutorialProgress(currentStep = 2, totalSteps = 5),
        )

        composeRule.onNodeWithText("2 / 5").assertIsDisplayed()
    }

    @Test
    fun `overlay hides previous button when previousLabel is null`() {
        setTutorialContent(
            previousLabel = null,
            onPreviousClick = {},
        )

        composeRule.onNodeWithText("Back").assertDoesNotExist()
    }

    @Test
    fun `overlay hides previous button when onPreviousClick is null`() {
        setTutorialContent(
            previousLabel = "Back",
            onPreviousClick = null,
        )

        composeRule.onNodeWithText("Back").assertDoesNotExist()
    }

    @Test
    fun `clicking previous button invokes onPreviousClick when previousLabel is provided`() {
        var previousClicks = 0
        setTutorialContent(
            previousLabel = "Back",
            onPreviousClick = { previousClicks++ },
        )

        composeRule.onNodeWithText("Back").performClick()

        assertEquals(1, previousClicks)
    }

    @Test
    fun resolvesDefaultNavigationLabelsFromResources() {
        var isFinalStep by mutableStateOf(false)

        composeRule.setContent {
            MaterialTheme {
                val overlayState = rememberTutorialOverlayState()
                CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Button(
                            onClick = {},
                            modifier = Modifier.tutorialTarget(TestTargetKey.PRIMARY_ACTION),
                        ) {
                            Text("Primary")
                        }
                        TutorialOverlay(
                            stepKey = TestTargetKey.PRIMARY_ACTION,
                            targetBoundsInWindow = overlayState.boundsFor(TestTargetKey.PRIMARY_ACTION),
                            content = TutorialTooltipContent(
                                title = "Tap primary action",
                                description = "Use this button to start playback.",
                                isFinalStep = isFinalStep,
                            ),
                            onNextClick = {},
                            onDismissClick = {},
                            config = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Next").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close tutorial").assertIsDisplayed()

        isFinalStep = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Done").assertIsDisplayed()
    }

    @Test
    fun exposesHeadingAndProgressAccessibilitySemantics() {
        setTutorialContent(
            progress = TutorialProgress(currentStep = 2, totalSteps = 5),
        )

        composeRule.onNodeWithText("Tap primary action")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithText("2 / 5").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Step 2 of 5").assertIsDisplayed()
    }

    @Test
    fun invokesOnRequestScrollToTargetWhenTargetBoundsAreNull() {
        val requestedKeys = mutableListOf<Any>()

        composeRule.setContent {
            MaterialTheme {
                TutorialOverlay(
                    stepKey = TestTargetKey.PRIMARY_ACTION,
                    targetBoundsInWindow = null,
                    content = TutorialTooltipContent(
                        title = "Off-screen target",
                        description = "Scroll to reveal target.",
                    ),
                    onNextClick = {},
                    onDismissClick = {},
                    onRequestScrollToTarget = { requestedKeys.add(it) },
                    config = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                )
            }
        }

        composeRule.runOnIdle {
            assertEquals(listOf<Any>(TestTargetKey.PRIMARY_ACTION), requestedKeys)
        }
    }

    @Test
    fun systemBackFollowsBackBehaviorSetting() {
        var backBehavior by mutableStateOf(TutorialBackBehavior.STEP_BACK_OR_DISMISS)
        var previousClicks = 0
        var dismissClicks = 0
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            MaterialTheme {
                backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                val overlayState = rememberTutorialOverlayState()
                CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Button(
                            onClick = {},
                            modifier = Modifier.tutorialTarget(TestTargetKey.PRIMARY_ACTION),
                        ) {
                            Text("Primary")
                        }
                        TutorialOverlay(
                            stepKey = TestTargetKey.PRIMARY_ACTION,
                            targetBoundsInWindow = overlayState.boundsFor(TestTargetKey.PRIMARY_ACTION),
                            content = TutorialTooltipContent(
                                title = "Tap primary action",
                                description = "Use this button to start playback.",
                                previousLabel = "Previous",
                            ),
                            onNextClick = {},
                            onDismissClick = { dismissClicks++ },
                            onPreviousClick = { previousClicks++ },
                            backBehavior = backBehavior,
                            config = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            backDispatcher?.onBackPressed()
        }
        composeRule.runOnIdle {
            assertEquals(1, previousClicks)
            assertEquals(0, dismissClicks)
        }

        backBehavior = TutorialBackBehavior.ALWAYS_DISMISS
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            backDispatcher?.onBackPressed()
        }
        composeRule.runOnIdle {
            assertEquals(1, previousClicks)
            assertEquals(1, dismissClicks)
        }
    }

    @Test
    fun delaysDisplayUntilSettleDelayElapsesOnInitialEntry() {
        var displayedCount = 0
        composeRule.mainClock.autoAdvance = false

        try {
            setTutorialContent(
                onDisplayed = { displayedCount++ },
                config = TutorialOverlayConfig(
                    motion = TutorialMotionSpec(
                        settleDelayMs = DEFAULT_TUTORIAL_SETTLE_DELAY_MS,
                        enterDurationMs = 0,
                        exitDurationMs = 0,
                    ),
                ),
            )

            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(40L)

            composeRule.onNodeWithText("Tap primary action").assertDoesNotExist()
            assertEquals(0, displayedCount)

            composeRule.mainClock.advanceTimeBy(DEFAULT_TUTORIAL_SETTLE_DELAY_MS)
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Tap primary action").assertIsDisplayed()
            assertEquals(1, displayedCount)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun displaysImmediatelyWhenSettleDelayIsZeroAndRevealDisabled() {
        var displayedCount = 0

        setTutorialContent(
            onDisplayed = { displayedCount++ },
            config = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Tap primary action").assertIsDisplayed()
        assertEquals(1, displayedCount)
    }

    @Test
    fun completesInitialRevealAnimationAndDisplaysTooltip() {
        var displayedCount = 0
        composeRule.mainClock.autoAdvance = false

        try {
            setTutorialContent(
                onDisplayed = { displayedCount++ },
                config = TutorialOverlayConfig(
                    motion = TutorialMotionSpec(
                        settleDelayMs = 0L,
                        enterDurationMs = DEFAULT_TUTORIAL_REVEAL_DURATION_MS,
                        exitDurationMs = 0,
                    ),
                ),
            )

            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(DEFAULT_TUTORIAL_REVEAL_DURATION_MS.toLong())
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Tap primary action").assertIsDisplayed()
            assertEquals(1, displayedCount)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun playsReverseExitRevealBeforeInvokingOnExitAnimationFinished() {
        var activeStep by mutableStateOf<TestTargetKey?>(TestTargetKey.PRIMARY_ACTION)
        var exitFinishedCount = 0
        composeRule.mainClock.autoAdvance = false

        try {
            composeRule.setContent {
                MaterialTheme {
                    val overlayState = rememberTutorialOverlayState()
                    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Button(
                                onClick = {},
                                modifier = Modifier.tutorialTarget(TestTargetKey.PRIMARY_ACTION),
                            ) {
                                Text("Primary")
                            }
                            TutorialOverlay(
                                stepKey = activeStep,
                                targetBoundsInWindow = activeStep?.let { overlayState.boundsFor(it) },
                                content = activeStep?.let {
                                    TutorialTooltipContent(
                                        title = "Tap primary action",
                                        description = "Use this button to start playback.",
                                    )
                                },
                                onNextClick = {},
                                onDismissClick = {},
                                config = TutorialOverlayConfig(
                                    motion = TutorialMotionSpec(
                                        settleDelayMs = 0L,
                                        enterDurationMs = 0,
                                        exitDurationMs = DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS,
                                    ),
                                ),
                                onExitAnimationFinished = { exitFinishedCount++ },
                            )
                        }
                    }
                }
            }

            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Tap primary action").assertIsDisplayed()

            activeStep = null
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(50L)

            assertEquals(0, exitFinishedCount)

            composeRule.mainClock.advanceTimeBy(DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS.toLong())
            composeRule.waitForIdle()

            assertEquals(1, exitFinishedCount)
            composeRule.onNodeWithText("Tap primary action").assertDoesNotExist()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun customScrimEffectStrategyIsInvokedAndStepTapHintOverrideTakesEffect() {
        var scrimDrawCount = 0
        var customTapHintRenderCount = 0
        var tapHintOverride by mutableStateOf<TutorialTapHintEffect?>(
            object : TutorialTapHintEffect {
                @androidx.compose.runtime.Composable
                override fun Render(
                    targetRect: androidx.compose.ui.geometry.Rect,
                    revealProgress: () -> Float,
                    modifier: Modifier,
                ) {
                    customTapHintRenderCount++
                }
            },
        )

        composeRule.setContent {
            MaterialTheme {
                val overlayState = rememberTutorialOverlayState()
                CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Button(
                            onClick = {},
                            modifier = Modifier.tutorialTarget(TestTargetKey.PRIMARY_ACTION),
                        ) {
                            Text("Primary")
                        }
                        TutorialOverlay(
                            stepKey = TestTargetKey.PRIMARY_ACTION,
                            targetBoundsInWindow = overlayState.boundsFor(TestTargetKey.PRIMARY_ACTION),
                            content = TutorialTooltipContent(
                                title = "Custom effect step",
                                description = "Uses custom scrim and tap hint override.",
                                tapHintOverride = tapHintOverride,
                            ),
                            onNextClick = {},
                            onDismissClick = {},
                            config = TutorialOverlayConfig(
                                scrimEffect = TutorialScrimEffect { _, _, _, _ ->
                                    scrimDrawCount++
                                },
                                motion = TutorialMotionSpec.Instant,
                            ),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            assertTrue(scrimDrawCount > 0)
            assertTrue(customTapHintRenderCount > 0)
        }

        val countBeforeNone = customTapHintRenderCount
        tapHintOverride = TutorialTapHintEffect.None
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(countBeforeNone, customTapHintRenderCount)
        }
    }

    private fun setTutorialContent(
        onTargetClick: () -> Unit = {},
        onOutsideClick: () -> Unit = {},
        onNextClick: () -> Unit = {},
        onPreviousClick: (() -> Unit)? = null,
        previousLabel: String? = null,
        progress: TutorialProgress? = null,
        onDismissClick: () -> Unit = {},
        onDisplayed: () -> Unit = {},
        config: TutorialOverlayConfig = TutorialOverlayConfig(motion = TutorialMotionSpec.Instant),
    ) {
        composeRule.setContent {
            MaterialTheme {
                val overlayState = rememberTutorialOverlayState()
                CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            Button(
                                onClick = onTargetClick,
                                modifier = Modifier.tutorialTarget(TestTargetKey.PRIMARY_ACTION),
                            ) {
                                Text("Primary")
                            }
                            Button(onClick = onOutsideClick) {
                                Text("Outside")
                            }
                        }

                        TutorialOverlay(
                            stepKey = TestTargetKey.PRIMARY_ACTION,
                            targetBoundsInWindow = overlayState.boundsFor(TestTargetKey.PRIMARY_ACTION),
                            content = TutorialTooltipContent(
                                title = "Tap primary action",
                                description = "Use this button to start playback.",
                                nextLabel = "Next",
                                previousLabel = previousLabel,
                                progress = progress,
                            ),
                            onNextClick = onNextClick,
                            onDismissClick = onDismissClick,
                            onPreviousClick = onPreviousClick,
                            onDisplayed = onDisplayed,
                            config = config,
                        )
                    }
                }
            }
        }
    }
}
