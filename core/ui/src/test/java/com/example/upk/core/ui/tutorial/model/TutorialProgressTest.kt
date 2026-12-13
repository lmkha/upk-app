package com.example.upk.core.ui.tutorial.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialProgressTest {

    @Test
    fun `valid bounds create TutorialProgress with expected values`() {
        val singleStep = TutorialProgress(currentStep = 1, totalSteps = 1)
        val midFlow = TutorialProgress(currentStep = 2, totalSteps = 5)

        assertEquals(1, singleStep.currentStep)
        assertEquals(1, singleStep.totalSteps)
        assertEquals(2, midFlow.currentStep)
        assertEquals(5, midFlow.totalSteps)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `totalSteps of zero throws IllegalArgumentException`() {
        TutorialProgress(currentStep = 1, totalSteps = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `currentStep of zero throws IllegalArgumentException`() {
        TutorialProgress(currentStep = 0, totalSteps = 5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `currentStep greater than totalSteps throws IllegalArgumentException`() {
        TutorialProgress(currentStep = 6, totalSteps = 5)
    }
}
