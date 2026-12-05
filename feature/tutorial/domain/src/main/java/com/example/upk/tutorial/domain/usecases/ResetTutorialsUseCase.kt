package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.repository.TutorialRepository
import javax.inject.Inject

class ResetTutorialsUseCase @Inject constructor(
    private val repository: TutorialRepository,
) {
    suspend operator fun invoke(flow: TutorialFlow? = null) {
        if (flow == null) {
            repository.resetAll()
        } else {
            repository.resetFlow(flow.key)
        }
    }
}
