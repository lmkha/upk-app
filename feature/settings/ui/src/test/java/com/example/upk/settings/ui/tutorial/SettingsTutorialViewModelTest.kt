package com.example.upk.settings.ui.tutorial

import com.example.upk.core.domain.tutorial.TutorialSegmentExit
import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.SettingsIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTutorialViewModelTest {

    private fun createViewModel(
        startAtLastStep: Boolean = false,
        canGoBackToPreviousSegment: Boolean = false,
    ) = SettingsTutorialViewModel(
        startAtLastStep = startAtLastStep,
        canGoBackToPreviousSegment = canGoBackToPreviousSegment,
    )

    // ---------- Initial state ----------

    @Test
    fun `initial state starts at SELECT_DARK with SYSTEM sample theme`() {
        val viewModel = createViewModel()

        val state = viewModel.uiState.value

        assertEquals(SettingsTutorialStep.SELECT_DARK, state.currentStep)
        assertEquals(0, state.currentStepIndex)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
        assertFalse(state.sampleState.isLoading)
        assertFalse(state.canGoBack)
        assertNull(state.exit)
    }

    @Test
    fun `startAtLastStep initializes at TAP_BACK with canGoBack true`() {
        val viewModel = createViewModel(startAtLastStep = true)

        val state = viewModel.uiState.value

        assertEquals(SettingsTutorialStep.TAP_BACK, state.currentStep)
        assertEquals(3, state.currentStepIndex)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
        assertTrue(state.canGoBack)
        assertNull(state.exit)
    }

    @Test
    fun `SETTINGS_TUTORIAL_STEP_COUNT matches SettingsTutorialStep entries size`() {
        assertEquals(SettingsTutorialStep.entries.size, SETTINGS_TUTORIAL_STEP_COUNT)
    }

    // ---------- Forward progression ----------

    @Test
    fun `completing all 4 steps via actions emits COMPLETED exit`() {
        val viewModel = createViewModel()

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.DARK)),
        )
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, viewModel.uiState.value.currentStep)

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_SYSTEM, viewModel.uiState.value.currentStep)

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.SYSTEM)),
        )
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.TAP_BACK, viewModel.uiState.value.currentStep)

        viewModel.onIntent(SettingsTutorialIntent.BackClicked)

        val finalState = viewModel.uiState.value
        assertNull(finalState.currentStep)
        assertEquals(TutorialSegmentExit.COMPLETED, finalState.exit)
    }

    @Test
    fun `selecting non-matching theme updates sample state without advancing step`() {
        val viewModel = createViewModel()

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )

        val state = viewModel.uiState.value
        assertEquals(ThemeMode.LIGHT, state.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_DARK, state.currentStep)
        assertNull(state.exit)
    }

    @Test
    fun `BackClicked is ignored on non-matching steps`() {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.BackClicked)

        assertEquals(SettingsTutorialStep.SELECT_DARK, viewModel.uiState.value.currentStep)
        assertNull(viewModel.uiState.value.exit)
    }

    @Test
    fun `clicking Next advances through all 4 steps and emits COMPLETED`() {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, viewModel.uiState.value.currentStep)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_SYSTEM, viewModel.uiState.value.currentStep)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.TAP_BACK, viewModel.uiState.value.currentStep)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertNull(viewModel.uiState.value.currentStep)
        assertEquals(TutorialSegmentExit.COMPLETED, viewModel.uiState.value.exit)
    }

    // ---------- Backward progression & skip ----------

    @Test
    fun `clicking Previous moves backward through steps and restores sample theme`() {
        val viewModel = createViewModel(startAtLastStep = true)

        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)
        assertEquals(SettingsTutorialStep.SELECT_SYSTEM, viewModel.uiState.value.currentStep)
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)

        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, viewModel.uiState.value.currentStep)
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.sampleState.themeMode)

        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)
        assertEquals(SettingsTutorialStep.SELECT_DARK, viewModel.uiState.value.currentStep)
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)
        assertNull(viewModel.uiState.value.exit)
    }

    @Test
    fun `clicking Previous on first step is ignored when canGoBackToPreviousSegment is false`() {
        val viewModel = createViewModel(canGoBackToPreviousSegment = false)

        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)

        assertEquals(SettingsTutorialStep.SELECT_DARK, viewModel.uiState.value.currentStep)
        assertNull(viewModel.uiState.value.exit)
    }

    @Test
    fun `clicking Previous on first step emits PREVIOUS exit when canGoBackToPreviousSegment is true`() {
        val viewModel = createViewModel(canGoBackToPreviousSegment = true)

        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.PREVIOUS, state.exit)
    }

    @Test
    fun `clicking Skip emits SKIPPED exit`() {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.SKIPPED, state.exit)
    }

    @Test
    fun `sampleStateForStep returns deterministic sample theme for every step`() {
        assertEquals(ThemeMode.SYSTEM, sampleStateForStep(SettingsTutorialStep.SELECT_DARK).themeMode)
        assertEquals(ThemeMode.DARK, sampleStateForStep(SettingsTutorialStep.SELECT_LIGHT).themeMode)
        assertEquals(ThemeMode.LIGHT, sampleStateForStep(SettingsTutorialStep.SELECT_SYSTEM).themeMode)
        assertEquals(ThemeMode.SYSTEM, sampleStateForStep(SettingsTutorialStep.TAP_BACK).themeMode)
    }

    @Test
    fun `advancing after non-matching theme restores deterministic next step theme`() {
        val viewModel = createViewModel()
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.DARK)),
        )

        val state = viewModel.uiState.value
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, state.currentStep)
        assertEquals(ThemeMode.DARK, state.sampleState.themeMode)
    }

    @Test
    fun `subsequent intents after exit are ignored`() {
        val viewModel = createViewModel(canGoBackToPreviousSegment = true)
        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(TutorialSegmentExit.SKIPPED, state.exit)
    }
}
