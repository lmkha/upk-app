package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.FakeTutorialRepository
import com.example.upk.tutorial.domain.models.TutorialFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CompleteTutorialUseCaseTest {

    private lateinit var repository: FakeTutorialRepository
    private lateinit var useCase: CompleteTutorialUseCase

    @Before
    fun setUp() {
        repository = FakeTutorialRepository()
        useCase = CompleteTutorialUseCase(repository)
    }

    @Test
    fun `marks flow completed with its current key and version`() = runBlocking {
        useCase(TutorialFlow.PLAYER_SANDBOX)

        assertEquals(1, repository.markCompletedCallCount)
        assertEquals(TutorialFlow.PLAYER_SANDBOX.key, repository.lastMarkedFlowKey)
        assertEquals(TutorialFlow.PLAYER_SANDBOX.version, repository.lastMarkedVersion)
    }
}
