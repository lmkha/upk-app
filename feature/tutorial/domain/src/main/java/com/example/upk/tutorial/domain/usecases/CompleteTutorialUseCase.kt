package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.repository.TutorialRepository
import javax.inject.Inject

class CompleteTutorialUseCase @Inject constructor(
    private val repository: TutorialRepository,
) {
    suspend operator fun invoke(flow: TutorialFlow) {
        repository.markCompleted(flow.key, flow.version)
    }
}
