package com.example.upk.home.ui.tutorial.opensettings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeOpenSettingsTutorialViewModelTest {

    @Test
    fun `HomeOpenSettingsTutorialSegment stepCount matches entries size`() {
        assertEquals(
            HomeOpenSettingsTutorialStep.entries.size,
            HomeOpenSettingsTutorialSegment.stepCount,
        )
    }

    @Test
    fun `initial state has null activeStep and pendingAdvance false`() {
        val viewModel = HomeOpenSettingsTutorialViewModel()

        val state = viewModel.uiState.value

        assertNull(state.activeStep)
        assertFalse(state.pendingAdvance)
    }

    @Test
    fun `StepChanged updates activeStep and OpenSettingsClicked sets pendingAdvance when active`() {
        val viewModel = HomeOpenSettingsTutorialViewModel()

        viewModel.onIntent(
            HomeOpenSettingsTutorialIntent.StepChanged(HomeOpenSettingsTutorialStep.OPEN_SETTINGS),
        )
        assertEquals(HomeOpenSettingsTutorialStep.OPEN_SETTINGS, viewModel.uiState.value.activeStep)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)
        assertTrue(viewModel.uiState.value.pendingAdvance)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.AdvanceConsumed)
        assertFalse(viewModel.uiState.value.pendingAdvance)
    }

    @Test
    fun `OpenSettingsClicked is ignored when activeStep is null`() {
        val viewModel = HomeOpenSettingsTutorialViewModel()

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)

        assertFalse(viewModel.uiState.value.pendingAdvance)
    }
}
