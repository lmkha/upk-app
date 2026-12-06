package com.example.upk.home.ui.tutorial.appearance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.home.ui.tutorial.HomeTutorialTarget
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialStep
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AppearanceHomeTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialStep {
    OPEN_SETTINGS(HomeTutorialTarget.OPEN_SETTINGS_BUTTON),
    ;

    override val flow: TutorialFlow = TutorialFlow.SETTINGS_APPEARANCE
}

data class AppearanceHomeTutorialUiState(
    val currentStep: AppearanceHomeTutorialStep? = AppearanceHomeTutorialStep.OPEN_SETTINGS,
    val isFinished: Boolean = false,
)

sealed interface AppearanceHomeTutorialIntent {
    data object OpenSettingsClicked : AppearanceHomeTutorialIntent
    data object NextClicked : AppearanceHomeTutorialIntent
    data object SkipClicked : AppearanceHomeTutorialIntent
}

@HiltViewModel
class AppearanceHomeTutorialViewModel @Inject constructor(
    private val completeTutorialUseCase: CompleteTutorialUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppearanceHomeTutorialUiState())
    val uiState: StateFlow<AppearanceHomeTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: AppearanceHomeTutorialIntent) {
        when (intent) {
            AppearanceHomeTutorialIntent.OpenSettingsClicked,
            AppearanceHomeTutorialIntent.NextClicked,
            AppearanceHomeTutorialIntent.SkipClicked,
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
                completeTutorialUseCase(AppearanceHomeTutorialStep.OPEN_SETTINGS.flow)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Keep tutorial dismissed even if persistence fails.
            }
        }
    }
}
