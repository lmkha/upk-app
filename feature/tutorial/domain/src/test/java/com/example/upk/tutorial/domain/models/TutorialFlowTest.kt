package com.example.upk.tutorial.domain.models

import org.junit.Assert.assertEquals
import org.junit.Test

class TutorialFlowTest {

    @Test
    fun `accepts non-blank key and version of at least 1`() {
        val flow = TutorialFlow(key = "sample_flow", version = 1)

        assertEquals("sample_flow", flow.key)
        assertEquals(1, flow.version)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty key throws IllegalArgumentException`() {
        TutorialFlow(key = "", version = 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `whitespace-only key throws IllegalArgumentException`() {
        TutorialFlow(key = "   ", version = 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zero version throws IllegalArgumentException`() {
        TutorialFlow(key = "sample_flow", version = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative version throws IllegalArgumentException`() {
        TutorialFlow(key = "sample_flow", version = -1)
    }
}
