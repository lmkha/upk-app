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
        assertNull(state.exit)
    }

    @Test
    fun `completing all 4 steps continues to home without marking flow completed yet`() = runTest {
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
        assertEquals(SettingsTutorialExit.CONTINUE_TO_HOME, finalState.exit)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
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
        assertNull(state.exit)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    @Test
    fun `BackClicked is ignored on non-matching steps`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.BackClicked)

        assertEquals(SettingsTutorialStep.SELECT_DARK, viewModel.uiState.value.currentStep)
        assertNull(viewModel.uiState.value.exit)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    @Test
    fun `clicking Next advances through all 4 steps and continues to home`() = runTest {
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
        assertEquals(SettingsTutorialExit.CONTINUE_TO_HOME, viewModel.uiState.value.exit)
        assertEquals(0, tutorialRepository.markCompletedCallCount)
    }

    @Test
    fun `clicking Skip finishes immediately and persists completion`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertEquals(SettingsTutorialExit.SKIPPED, state.exit)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.version, tutorialRepository.lastMarkedVersion)
    }

    @Test
    fun `skip still exits tutorial when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel()

        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)

        assertEquals(SettingsTutorialExit.SKIPPED, viewModel.uiState.value.exit)
        assertNull(viewModel.uiState.value.currentStep)
    }
}
