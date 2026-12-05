package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.FakeTutorialRepository
import com.example.upk.tutorial.domain.models.TutorialFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ResetTutorialsUseCaseTest {

    private lateinit var repository: FakeTutorialRepository
    private lateinit var useCase: ResetTutorialsUseCase

    @Before
    fun setUp() {
        repository = FakeTutorialRepository(
            initialVersions = mapOf(
                TutorialFlow.PLAYER_SANDBOX.key to TutorialFlow.PLAYER_SANDBOX.version,
                TutorialFlow.SOUND_EFFECTS.key to TutorialFlow.SOUND_EFFECTS.version,
            ),
        )
        useCase = ResetTutorialsUseCase(repository)
    }

    @Test
    fun `resets only the requested flow when flow is specified`() = runBlocking {
        useCase(TutorialFlow.PLAYER_SANDBOX)

        assertEquals(1, repository.resetFlowCallCount)
        assertEquals(TutorialFlow.PLAYER_SANDBOX.key, repository.lastResetFlowKey)
        assertEquals(0, repository.resetAllCallCount)
        assertEquals(0, repository.observeCompletedVersion(TutorialFlow.PLAYER_SANDBOX.key).first())
        assertEquals(
            TutorialFlow.SOUND_EFFECTS.version,
            repository.observeCompletedVersion(TutorialFlow.SOUND_EFFECTS.key).first(),
        )
    }

    @Test
    fun `resets all flows when flow is null`() = runBlocking {
        useCase()

        assertEquals(1, repository.resetAllCallCount)
        assertEquals(0, repository.resetFlowCallCount)
        assertEquals(0, repository.observeCompletedVersion(TutorialFlow.PLAYER_SANDBOX.key).first())
        assertEquals(0, repository.observeCompletedVersion(TutorialFlow.SOUND_EFFECTS.key).first())
    }
}
