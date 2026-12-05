package com.example.upk.ui.app

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import com.example.upk.tutorial.domain.usecases.ObserveTutorialCompletedUseCase
import com.example.upk.tutorial.domain.usecases.ResetTutorialsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TutorialScreenViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `starts at tap green step when tutorial has not been completed`() = runTest {
        val repository = FakeTutorialRepository()
        val viewModel = createViewModel(repository)

        assertEquals(ColorTutorialStep.TAP_GREEN, viewModel.uiState.value.currentStep)
        assertFalse(viewModel.uiState.value.isTutorialCompleted)
        assertEquals("None", viewModel.uiState.value.demoState.selectedValue)
    }

    @Test
    fun `does not show tutorial overlay when flow is already completed`() = runTest {
        val repository = FakeTutorialRepository(
            initialVersions = mapOf(TutorialFlow.COLOR_DEMO.key to TutorialFlow.COLOR_DEMO.version),
        )
        val viewModel = createViewModel(repository)

        assertNull(viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isTutorialCompleted)
    }

    @Test
    fun `tapping highlighted colors in order updates value advances steps and persists completion`() = runTest {
        val repository = FakeTutorialRepository()
        val viewModel = createViewModel(repository)

        viewModel.onIntent(TutorialScreenIntent.DemoAction(ColorDemoIntent.ColorSelected(DemoColor.GREEN)))
        assertEquals("Green", viewModel.uiState.value.demoState.selectedValue)
        assertEquals(ColorTutorialStep.TAP_RED, viewModel.uiState.value.currentStep)

        viewModel.onIntent(TutorialScreenIntent.DemoAction(ColorDemoIntent.ColorSelected(DemoColor.RED)))
        assertEquals("Red", viewModel.uiState.value.demoState.selectedValue)
        assertEquals(ColorTutorialStep.TAP_BLUE, viewModel.uiState.value.currentStep)

        viewModel.onIntent(TutorialScreenIntent.DemoAction(ColorDemoIntent.ColorSelected(DemoColor.BLUE)))
        assertEquals("Blue", viewModel.uiState.value.demoState.selectedValue)
        assertEquals(ColorTutorialStep.TAP_ORANGE, viewModel.uiState.value.currentStep)

        viewModel.onIntent(TutorialScreenIntent.DemoAction(ColorDemoIntent.ColorSelected(DemoColor.ORANGE)))
        assertEquals("Orange", viewModel.uiState.value.demoState.selectedValue)
        assertNull(viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isTutorialCompleted)
        assertEquals(
            TutorialFlow.COLOR_DEMO.version,
            repository.completedVersion(TutorialFlow.COLOR_DEMO.key),
        )
    }

    @Test
    fun `tapping non highlighted color updates value without advancing step`() = runTest {
        val repository = FakeTutorialRepository()
        val viewModel = createViewModel(repository)

        viewModel.onIntent(TutorialScreenIntent.DemoAction(ColorDemoIntent.ColorSelected(DemoColor.BLUE)))

        assertEquals("Blue", viewModel.uiState.value.demoState.selectedValue)
        assertEquals(ColorTutorialStep.TAP_GREEN, viewModel.uiState.value.currentStep)
    }

    @Test
    fun `clicking next applies current step color and advances step`() = runTest {
        val repository = FakeTutorialRepository()
        val viewModel = createViewModel(repository)

        viewModel.onIntent(TutorialScreenIntent.NextClicked)

        assertEquals("Green", viewModel.uiState.value.demoState.selectedValue)
        assertEquals(ColorTutorialStep.TAP_RED, viewModel.uiState.value.currentStep)
    }

    @Test
    fun `skipping clears overlay and persists completion`() = runTest {
        val repository = FakeTutorialRepository()
        val viewModel = createViewModel(repository)

        viewModel.onIntent(TutorialScreenIntent.SkipClicked)

        assertNull(viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isTutorialCompleted)
        assertEquals(1, repository.markCompletedCallCount)
    }

    @Test
    fun `replaying tutorial resets persistence and restarts from first step`() = runTest {
        val repository = FakeTutorialRepository(
            initialVersions = mapOf(TutorialFlow.COLOR_DEMO.key to TutorialFlow.COLOR_DEMO.version),
        )
        val viewModel = createViewModel(repository)

        viewModel.onIntent(TutorialScreenIntent.DemoAction(ColorDemoIntent.ReplayTutorialClicked))

        assertEquals(ColorTutorialStep.TAP_GREEN, viewModel.uiState.value.currentStep)
        assertEquals("None", viewModel.uiState.value.demoState.selectedValue)
        assertFalse(viewModel.uiState.value.isTutorialCompleted)
        assertEquals(1, repository.resetFlowCallCount)
        assertEquals(0, repository.completedVersion(TutorialFlow.COLOR_DEMO.key))
    }

    private fun createViewModel(repository: FakeTutorialRepository): TutorialScreenViewModel =
        TutorialScreenViewModel(
            observeTutorialCompleted = ObserveTutorialCompletedUseCase(repository),
            completeTutorial = CompleteTutorialUseCase(repository),
            resetTutorials = ResetTutorialsUseCase(repository),
        )
}
