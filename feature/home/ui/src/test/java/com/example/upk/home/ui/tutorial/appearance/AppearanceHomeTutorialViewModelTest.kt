package com.example.upk.home.ui.tutorial.appearance

import com.example.upk.home.ui.FakeTutorialRepository
import com.example.upk.home.ui.MainDispatcherRule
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

class AppearanceHomeTutorialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var tutorialRepository: FakeTutorialRepository

    @Before
    fun setUp() {
        tutorialRepository = FakeTutorialRepository()
    }

    private fun createViewModel() = AppearanceHomeTutorialViewModel(
        completeTutorialUseCase = CompleteTutorialUseCase(tutorialRepository),
    )

    @Test
    fun `initial state starts at OPEN_SETTINGS step`() {
        val viewModel = createViewModel()

        val state = viewModel.uiState.value
        assertEquals(AppearanceHomeTutorialStep.OPEN_SETTINGS, state.currentStep)
        assertFalse(state.isFinished)
    }

    @Test
    fun `tapping OpenSettings finishes tutorial and persists SETTINGS_APPEARANCE completion`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(AppearanceHomeTutorialIntent.OpenSettingsClicked)

        val state = viewModel.uiState.value
        assertNull(state.currentStep)
        assertTrue(state.isFinished)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.key, tutorialRepository.lastMarkedFlowKey)
        assertEquals(TutorialFlow.SETTINGS_APPEARANCE.version, tutorialRepository.lastMarkedVersion)
    }

    @Test
    fun `clicking Next finishes tutorial and persists completion`() = runTest {
        val viewModel = createViewModel()

        viewModel.onIntent(AppearanceHomeTutorialIntent.NextClicked)

        assertTrue(viewModel.uiState.value.isFinished)
        assertNull(viewModel.uiState.value.currentStep)
        assertEquals(1, tutorialRepository.markCompletedCallCount)
    }

    @Test
    fun `clicking Skip finishes tutorial even when persistence fails`() = runTest {
        tutorialRepository.markCompletedError = RuntimeException("Disk full")
        val viewModel = createViewModel()

        viewModel.onIntent(AppearanceHomeTutorialIntent.SkipClicked)

        assertTrue(viewModel.uiState.value.isFinished)
        assertNull(viewModel.uiState.value.currentStep)
    }
}
