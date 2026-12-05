package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.repository.TutorialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ObserveTutorialCompletedUseCase @Inject constructor(
    private val repository: TutorialRepository,
) {
    operator fun invoke(flow: TutorialFlow): Flow<Boolean> =
        repository.observeCompletedVersion(flow.key)
            .map { completedVersion -> completedVersion >= flow.version }
            .distinctUntilChanged()
}
