package com.example.upk.settings.ui.tutorial

import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.SettingsIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTutorialViewModelTest {

    @Test
    fun `SettingsTutorialSegment stepCount matches SettingsTutorialStep entries size`() {
        assertEquals(SettingsTutorialStep.entries.size, SettingsTutorialSegment.stepCount)
    }

    @Test
    fun `initial state starts with null activeStep and SYSTEM sample theme`() {
        val viewModel = SettingsTutorialViewModel()

        val state = viewModel.uiState.value

        assertNull(state.activeStep)
        assertEquals(SettingsTutorialStep.SELECT_DARK, state.lastActiveStep)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
        assertFalse(state.sampleState.isLoading)
        assertFalse(state.pendingAdvance)
    }

    @Test
    fun `sampleStateForStep returns deterministic sample theme and loaded state for every step`() {
        assertEquals(ThemeMode.SYSTEM, sampleStateForStep(SettingsTutorialStep.SELECT_DARK).themeMode)
        assertEquals(ThemeMode.DARK, sampleStateForStep(SettingsTutorialStep.SELECT_LIGHT).themeMode)
        assertEquals(ThemeMode.LIGHT, sampleStateForStep(SettingsTutorialStep.SELECT_SYSTEM).themeMode)
        assertEquals(ThemeMode.SYSTEM, sampleStateForStep(SettingsTutorialStep.TAP_BACK).themeMode)
    }

    @Test
    fun `StepChanged updates activeStep, lastActiveStep, and deterministic sampleState`() {
        val viewModel = SettingsTutorialViewModel()

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_LIGHT))
        var state = viewModel.uiState.value
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, state.activeStep)
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, state.lastActiveStep)
        assertEquals(ThemeMode.DARK, state.sampleState.themeMode)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))
        state = viewModel.uiState.value
        assertEquals(SettingsTutorialStep.SELECT_DARK, state.activeStep)
        assertEquals(SettingsTutorialStep.SELECT_DARK, state.lastActiveStep)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
    }

    @Test
    fun `StepChanged with identical activeStep preserves off-step preview theme`() {
        val viewModel = SettingsTutorialViewModel()
        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))

        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)
    }

    @Test
    fun `StepChanged null preserves lastActiveStep and sampleState during exit animation`() {
        val viewModel = SettingsTutorialViewModel()
        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_SYSTEM))
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(null))

        val state = viewModel.uiState.value
        assertNull(state.activeStep)
        assertEquals(SettingsTutorialStep.SELECT_SYSTEM, state.lastActiveStep)
        assertEquals(ThemeMode.LIGHT, state.sampleState.themeMode)
    }

    @Test
    fun `matching theme selection sets pendingAdvance and AdvanceConsumed clears it`() {
        val viewModel = SettingsTutorialViewModel()

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.DARK)),
        )
        assertTrue(viewModel.uiState.value.pendingAdvance)
        viewModel.onIntent(SettingsTutorialIntent.AdvanceConsumed)
        assertFalse(viewModel.uiState.value.pendingAdvance)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_LIGHT))
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )
        assertTrue(viewModel.uiState.value.pendingAdvance)
        viewModel.onIntent(SettingsTutorialIntent.AdvanceConsumed)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_SYSTEM))
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.SYSTEM)),
        )
        assertTrue(viewModel.uiState.value.pendingAdvance)
    }

    @Test
    fun `non-matching theme selection previews theme without setting pendingAdvance`() {
        val viewModel = SettingsTutorialViewModel()
        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )

        val state = viewModel.uiState.value
        assertFalse(state.pendingAdvance)
        assertEquals(ThemeMode.LIGHT, state.sampleState.themeMode)
    }

    @Test
    fun `BackClicked sets pendingAdvance only when activeStep is TAP_BACK`() {
        val viewModel = SettingsTutorialViewModel()
        viewModel.onIntent(SettingsTutorialIntent.BackClicked)
        assertFalse(viewModel.uiState.value.pendingAdvance)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))
        viewModel.onIntent(SettingsTutorialIntent.BackClicked)
        assertFalse(viewModel.uiState.value.pendingAdvance)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.TAP_BACK))
        viewModel.onIntent(SettingsTutorialIntent.BackClicked)
        assertTrue(viewModel.uiState.value.pendingAdvance)
    }

    @Test
    fun `non-theme intents and theme selection when activeStep is null are ignored`() {
        val viewModel = SettingsTutorialViewModel()

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.DARK)),
        )
        assertFalse(viewModel.uiState.value.pendingAdvance)
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)

        viewModel.onIntent(SettingsTutorialIntent.StepChanged(SettingsTutorialStep.SELECT_DARK))
        viewModel.onIntent(SettingsTutorialIntent.SettingsAction(SettingsIntent.ErrorMessageDismissed))
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.TutorialAutoLaunchConsumed),
        )
        assertFalse(viewModel.uiState.value.pendingAdvance)
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)
    }
}
