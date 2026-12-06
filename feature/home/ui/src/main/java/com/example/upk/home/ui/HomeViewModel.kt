package com.example.upk.home.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.ObserveTutorialCompletedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val shouldAutoLaunchTutorial: Boolean = false,
)

sealed interface HomeIntent {
    data object TutorialAutoLaunchConsumed : HomeIntent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val observeTutorialCompletedUseCase: ObserveTutorialCompletedUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    init {
        checkTutorialAutoLaunch()
    }

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.TutorialAutoLaunchConsumed -> {
                _uiState.update {
                    it.copy(shouldAutoLaunchTutorial = false)
                }
            }
        }
    }

    private fun checkTutorialAutoLaunch() {
        viewModelScope.launch {
            observeTutorialCompletedUseCase(TutorialFlow.HOME_ONBOARDING)
                .take(1)
                .catch { /* Do not auto-launch if tutorial preferences fail to load. */ }
                .collect { isCompleted ->
                    if (!isCompleted) {
                        _uiState.update {
                            it.copy(shouldAutoLaunchTutorial = true)
                        }
                    }
                }
        }
    }
}
