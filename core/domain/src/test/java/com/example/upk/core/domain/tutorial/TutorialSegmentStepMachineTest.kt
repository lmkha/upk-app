package com.example.upk.core.domain.tutorial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private enum class TestTargetKey : TutorialTargetKey {
    STEP_ONE,
    STEP_TWO,
    STEP_THREE,
}

private enum class TestStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    FIRST(TestTargetKey.STEP_ONE),
    SECOND(TestTargetKey.STEP_TWO),
    THIRD(TestTargetKey.STEP_THREE),
}

class TutorialSegmentStepMachineTest {

    private fun createMachine(
        steps: List<TestStep> = TestStep.entries,
        canGoBackToPreviousSegment: Boolean = false,
    ): TutorialSegmentStepMachine<TestStep, String> = TutorialSegmentStepMachine(
        steps = steps,
        canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        stateForStep = { step -> "state_${step.ordinal}" },
    )

    // ---------- Initialization & validation ----------

    @Test(expected = IllegalArgumentException::class)
    fun `empty steps throws IllegalArgumentException`() {
        createMachine(steps = emptyList())
    }

    @Test
    fun `initialState starts at first step with deterministic sample state`() {
        val machine = createMachine()

        val state = machine.initialState()

        assertEquals(TestStep.FIRST, state.currentStep)
        assertEquals(0, state.currentStepIndex)
        assertEquals("state_0", state.sampleState)
        assertFalse(state.canGoBack)
        assertNull(state.exit)
    }

    @Test
    fun `initialState with startAtLastStep starts at last step with last step sample state`() {
        val machine = createMachine()

        val state = machine.initialState(startAtLastStep = true)

        assertEquals(TestStep.THIRD, state.currentStep)
        assertEquals(2, state.currentStepIndex)
        assertEquals("state_2", state.sampleState)
        assertTrue(state.canGoBack)
        assertNull(state.exit)
    }

    @Test
    fun `canGoBack is true on first step only when canGoBackToPreviousSegment is true`() {
        val blockedMachine = createMachine(canGoBackToPreviousSegment = false)
        val allowedMachine = createMachine(canGoBackToPreviousSegment = true)

        val blockedState = blockedMachine.initialState()
        val allowedState = allowedMachine.initialState()

        assertFalse(blockedState.canGoBack)
        assertTrue(allowedState.canGoBack)
    }

    // ---------- Forward & backward progression ----------

    @Test
    fun `advance moves through all steps with deterministic sample state and emits COMPLETED on last step`() {
        val machine = createMachine()
        val initial = machine.initialState()

        val afterFirst = machine.advance(initial)
        assertEquals(TestStep.SECOND, afterFirst.currentStep)
        assertEquals(1, afterFirst.currentStepIndex)
        assertEquals("state_1", afterFirst.sampleState)
        assertNull(afterFirst.exit)

        val afterSecond = machine.advance(afterFirst)
        assertEquals(TestStep.THIRD, afterSecond.currentStep)
        assertEquals(2, afterSecond.currentStepIndex)
        assertEquals("state_2", afterSecond.sampleState)
        assertNull(afterSecond.exit)

        val afterThird = machine.advance(afterSecond)
        assertNull(afterThird.currentStep)
        assertNull(afterThird.currentStepIndex)
        assertEquals(TutorialSegmentExit.COMPLETED, afterThird.exit)
        assertFalse(afterThird.canGoBack)
    }

    @Test
    fun `previous moves backward through steps and restores deterministic sample state`() {
        val machine = createMachine()
        val last = machine.initialState(startAtLastStep = true)

        val second = machine.previous(last)
        assertEquals(TestStep.SECOND, second.currentStep)
        assertEquals(1, second.currentStepIndex)
        assertEquals("state_1", second.sampleState)

        val first = machine.previous(second)
        assertEquals(TestStep.FIRST, first.currentStep)
        assertEquals(0, first.currentStepIndex)
        assertEquals("state_0", first.sampleState)
        assertNull(first.exit)
    }

    @Test
    fun `previous on first step is ignored when canGoBackToPreviousSegment is false`() {
        val machine = createMachine(canGoBackToPreviousSegment = false)
        val initial = machine.initialState()

        val afterPrevious = machine.previous(initial)

        assertEquals(initial, afterPrevious)
    }

    @Test
    fun `previous on first step emits PREVIOUS exit when canGoBackToPreviousSegment is true`() {
        val machine = createMachine(canGoBackToPreviousSegment = true)
        val initial = machine.initialState()

        val afterPrevious = machine.previous(initial)

        assertNull(afterPrevious.currentStep)
        assertNull(afterPrevious.currentStepIndex)
        assertEquals(TutorialSegmentExit.PREVIOUS, afterPrevious.exit)
    }

    @Test
    fun `single-step machine emits COMPLETED on advance and PREVIOUS when allowed`() {
        val blockedMachine = createMachine(
            steps = listOf(TestStep.FIRST),
            canGoBackToPreviousSegment = false,
        )
        val allowedMachine = createMachine(
            steps = listOf(TestStep.FIRST),
            canGoBackToPreviousSegment = true,
        )

        val completedState = blockedMachine.advance(blockedMachine.initialState())
        val stayState = blockedMachine.previous(blockedMachine.initialState())
        val previousSegmentState = allowedMachine.previous(allowedMachine.initialState())

        assertEquals(TutorialSegmentExit.COMPLETED, completedState.exit)
        assertEquals(TestStep.FIRST, stayState.currentStep)
        assertNull(stayState.exit)
        assertEquals(TutorialSegmentExit.PREVIOUS, previousSegmentState.exit)
    }

    // ---------- Sample state updates, skip & post-exit immutability ----------

    @Test
    fun `updateSampleState updates sample state without changing step and next advance restores deterministic state`() {
        val machine = createMachine()
        val initial = machine.initialState()

        val mutated = machine.updateSampleState(initial) { "custom_override" }
        assertEquals(TestStep.FIRST, mutated.currentStep)
        assertEquals("custom_override", mutated.sampleState)

        val next = machine.advance(mutated)
        assertEquals(TestStep.SECOND, next.currentStep)
        assertEquals("state_1", next.sampleState)
    }

    @Test
    fun `skip emits SKIPPED exit and clears active step`() {
        val machine = createMachine()
        val initial = machine.initialState()

        val skipped = machine.skip(initial)

        assertNull(skipped.currentStep)
        assertNull(skipped.currentStepIndex)
        assertEquals(TutorialSegmentExit.SKIPPED, skipped.exit)
    }

    @Test
    fun `transitions after exit are ignored`() {
        val machine = createMachine(canGoBackToPreviousSegment = true)
        val exited = machine.skip(machine.initialState())

        val afterAdvance = machine.advance(exited)
        val afterPrevious = machine.previous(exited)
        val afterUpdate = machine.updateSampleState(exited) { "mutated" }
        val afterSkip = machine.skip(exited)

        assertEquals(exited, afterAdvance)
        assertEquals(exited, afterPrevious)
        assertEquals(exited, afterUpdate)
        assertEquals(exited, afterSkip)
    }
}
