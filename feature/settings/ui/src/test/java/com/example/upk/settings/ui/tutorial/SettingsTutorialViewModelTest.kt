package com.example.upk.settings.ui.tutorial

import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.FakeTutorialRepository
import com.example.upk.settings.ui.MainDispatcherRule
import com.example.upk.settings.ui.SettingsIntent
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SettingsTutorialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var tutorialRepository: FakeTutorialRepository

    @Before
    fun setUp() {
        tutorialRepository = FakeTutorialRepository()
    }

    private fun createViewModel() = SettingsTutorialViewModel(
        completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
    )

    @Test
    fun `initial state starts at SELECT_DARK with SYSTEM sample theme`() {
        val viewModel = createViewModel()

        val state = viewModel.uiState.value
        assertEquals(SettingsTutorialStep.SELECT_DARK, state.currentStep)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
        assertFalse(state.sampleState.isLoading)
        assertFalse(state.isFinished)
    }

    @Test
    fun `selecting matching theme advances through all steps and persists completion`() = runTest {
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
        val finalState = viewModel.uiState.value
        assertEquals(ThemeMode.SYSTEM, finalState.sampleState.themeMode)
        assertNull(finalState.currentStep)
        assertTrue(finalState.isFinished)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.version, tutorialRepository.lastMarkedVersion)
    }

    @Test
    fun `selecting non-matching theme updates sample state without advancing step`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )

        val state = viewModel.uiState.value
        assertEquals(ThemeMode.LIGHT, state.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_DARK, state.currentStep)
        assertFalse(state.isFinished)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    @Test
    fun `clicking Next simulates expected theme and advances until finished`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, viewModel.uiState.value.currentStep)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)
        assertEquals(SettingsTutorialStep.SELECT_SYSTEM, viewModel.uiState.value.currentStep)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)
        assertNull(viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isFinished)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
    }

    @Test
    fun `clicking Skip finishes immediately and persists completion`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertTrue(state.isFinished)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.version, tutorialRepository.lastMarkedVersion)
    }

    @Test
    fun `skip still finishes tutorial when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)

        assertTrue(viewModel.uiState.value.isFinished)
        assertNull(viewModel.uiState.value.currentStep)
    }
}
