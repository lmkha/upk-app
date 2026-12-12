package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import org.junit.Assert.assertEquals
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

    private fun setTutorialContent(
        onTargetClick: () -> Unit = {},
        onOutsideClick: () -> Unit = {},
        onNextClick: () -> Unit = {},
        onPreviousClick: (() -> Unit)? = null,
        previousLabel: String? = null,
        progress: TutorialProgress? = null,
        onDismissClick: () -> Unit = {},
        onDisplayed: () -> Unit = {},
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
                            settleDelayMs = 0L,
                        )
                    }
                }
            }
        }
    }
}
