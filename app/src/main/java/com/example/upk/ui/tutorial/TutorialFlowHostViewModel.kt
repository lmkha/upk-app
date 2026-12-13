package com.example.upk.ui.tutorial

import androidx.lifecycle.ViewModel
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.tutorial.domain.repository.TutorialFlowSessionManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow

/**
 * NavGraph-scoped lifecycle anchor that starts the tutorial session on entry and clears it when
 * the tutorial navigation graph leaves the back stack.
 */
@HiltViewModel(assistedFactory = TutorialFlowHostViewModel.Factory::class)
class TutorialFlowHostViewModel @AssistedInject constructor(
    @Assisted flow: TutorialFlow,
    @Assisted segments: List<TutorialSegmentDescriptor>,
    private val sessionManager: TutorialFlowSessionManager,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            flow: TutorialFlow,
            segments: List<TutorialSegmentDescriptor>,
        ): TutorialFlowHostViewModel
    }

    val sessionId: Long = sessionManager.start(flow = flow, segments = segments)

    val state: StateFlow<TutorialFlowState> = sessionManager.state

    public override fun onCleared() {
        sessionManager.clear(sessionId)
    }
}
