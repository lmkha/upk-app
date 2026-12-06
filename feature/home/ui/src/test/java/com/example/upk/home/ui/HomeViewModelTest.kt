package com.example.upk.home.ui

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.ObserveTutorialCompletedUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `shouldAutoLaunchTutorial is true when home tutorial is not completed`() = runTest {
        val repository = FakeTutorialRepository()

        val viewModel = HomeViewModel(
            observeTutorialCompletedUseCase = ObserveTutorialCompletedUseCase(repository),
        )

        assertTrue(viewModel.uiState.value.shouldAutoLaunchTutorial)
    }

    @Test
    fun `shouldAutoLaunchTutorial is false when home tutorial is already completed`() = runTest {
        val repository = FakeTutorialRepository(
            initialVersions = mapOf(
                TutorialFlow.HOME_ONBOARDING.key to TutorialFlow.HOME_ONBOARDING.version,
            ),
        )

        val viewModel = HomeViewModel(
            observeTutorialCompletedUseCase = ObserveTutorialCompletedUseCase(repository),
        )

        assertFalse(viewModel.uiState.value.shouldAutoLaunchTutorial)
    }

    @Test
    fun `consuming tutorial auto-launch clears shouldAutoLaunchTutorial`() = runTest {
        val repository = FakeTutorialRepository()
        val viewModel = HomeViewModel(
            observeTutorialCompletedUseCase = ObserveTutorialCompletedUseCase(repository),
        )
        assertTrue(viewModel.uiState.value.shouldAutoLaunchTutorial)

        viewModel.onIntent(HomeIntent.TutorialAutoLaunchConsumed)

        assertFalse(viewModel.uiState.value.shouldAutoLaunchTutorial)
    }

    @Test
    fun `tutorial observation error does not trigger auto-launch`() = runTest {
        val repository = FakeTutorialRepository().apply {
            observeError = IllegalStateException("Tutorial DataStore corrupted")
        }

        val viewModel = HomeViewModel(
            observeTutorialCompletedUseCase = ObserveTutorialCompletedUseCase(repository),
        )

        assertFalse(viewModel.uiState.value.shouldAutoLaunchTutorial)
    }
}
