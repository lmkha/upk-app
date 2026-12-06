package com.example.upk.home.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class HomeTutorialStep(
    internal val targetKey: HomeTutorialTarget,
) {
    OPEN_SETTINGS(HomeTutorialTarget.OPEN_SETTINGS_BUTTON),
}

data class HomeTutorialUiState(
    val currentStep: HomeTutorialStep? = HomeTutorialStep.OPEN_SETTINGS,
    val isFinished: Boolean = false,
)

sealed interface HomeTutorialIntent {
    data object OpenSettingsClicked : HomeTutorialIntent
    data object NextClicked : HomeTutorialIntent
    data object SkipClicked : HomeTutorialIntent
}

@HiltViewModel
class HomeTutorialViewModel @Inject constructor(
    private val completeTutorialUseCase: CompleteTutorialUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeTutorialUiState())
    val uiState: StateFlow<HomeTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: HomeTutorialIntent) {
        when (intent) {
            HomeTutorialIntent.OpenSettingsClicked,
            HomeTutorialIntent.NextClicked,
            HomeTutorialIntent.SkipClicked,
            -> finishAndPersist()
        }
    }

    private fun finishAndPersist() {
        if (_uiState.value.isFinished) return
        _uiState.update {
            it.copy(
                currentStep = null,
                isFinished = true,
            )
        }
        viewModelScope.launch {
            try {
                completeTutorialUseCase(TutorialFlow.SETTINGS_APPEARANCE)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Keep tutorial dismissed even if persistence fails.
            }
        }
    }
}
