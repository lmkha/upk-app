package com.example.upk.home.ui.tutorial.opensettings

import com.example.upk.core.domain.tutorial.TutorialSegmentExit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeOpenSettingsTutorialViewModelTest {

    private fun createViewModel(
        startAtLastStep: Boolean = false,
        canGoBackToPreviousSegment: Boolean = false,
    ) = HomeOpenSettingsTutorialViewModel(
        startAtLastStep = startAtLastStep,
        canGoBackToPreviousSegment = canGoBackToPreviousSegment,
    )

    // ---------- Initial state ----------

    @Test
    fun `initial state starts at OPEN_SETTINGS step`() {
        val viewModel = createViewModel()

        val state = viewModel.uiState.value

        assertEquals(HomeOpenSettingsTutorialStep.OPEN_SETTINGS, state.currentStep)
        assertEquals(0, state.currentStepIndex)
        assertFalse(state.canGoBack)
        assertNull(state.exit)
    }

    @Test
    fun `HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT matches entries size`() {
        assertEquals(
            HomeOpenSettingsTutorialStep.entries.size,
            HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT,
        )
    }

    @Test
    fun `startAtLastStep initializes at OPEN_SETTINGS and preserves canGoBack`() {
        val viewModel = createViewModel(
            startAtLastStep = true,
            canGoBackToPreviousSegment = true,
        )

        val state = viewModel.uiState.value

        assertEquals(HomeOpenSettingsTutorialStep.OPEN_SETTINGS, state.currentStep)
        assertTrue(state.canGoBack)
        assertNull(state.exit)
    }

    // ---------- Progression & exit ----------

    @Test
    fun `tapping OpenSettings emits COMPLETED exit`() {
        val viewModel = createViewModel()

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.COMPLETED, state.exit)
    }

    @Test
    fun `clicking Next emits COMPLETED exit`() {
        val viewModel = createViewModel()

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.NextClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.COMPLETED, state.exit)
    }

    @Test
    fun `clicking Skip emits SKIPPED exit`() {
        val viewModel = createViewModel()

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.SkipClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.SKIPPED, state.exit)
    }

    @Test
    fun `clicking Previous is ignored when canGoBackToPreviousSegment is false`() {
        val viewModel = createViewModel(canGoBackToPreviousSegment = false)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.PreviousClicked)

        val state = viewModel.uiState.value
        assertEquals(HomeOpenSettingsTutorialStep.OPEN_SETTINGS, state.currentStep)
        assertNull(state.exit)
    }

    @Test
    fun `clicking Previous emits PREVIOUS exit when canGoBackToPreviousSegment is true`() {
        val viewModel = createViewModel(canGoBackToPreviousSegment = true)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.PreviousClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.PREVIOUS, state.exit)
    }

    @Test
    fun `subsequent intents after exit are ignored`() {
        val viewModel = createViewModel(canGoBackToPreviousSegment = true)
        viewModel.onIntent(HomeOpenSettingsTutorialIntent.SkipClicked)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.NextClicked)

        assertEquals(TutorialSegmentExit.SKIPPED, viewModel.uiState.value.exit)
    }
}
