package com.example.upk.core.domain.tutorial

import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialSegmentIdTest {

    @Test
    fun `accepts non-blank id value`() {
        val id = TutorialSegmentId("settings_appearance")

        assertEquals("settings_appearance", id.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty id throws IllegalArgumentException`() {
        TutorialSegmentId("")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank id throws IllegalArgumentException`() {
        TutorialSegmentId("   ")
    }
}
