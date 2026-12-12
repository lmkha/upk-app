package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.FakeTutorialRepository
import com.example.upk.tutorial.domain.models.TutorialFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ResetTutorialsUseCaseTest {

    private val firstFlow = TutorialFlow(key = "first_flow", version = 1)
    private val secondFlow = TutorialFlow(key = "second_flow", version = 1)

    private lateinit var repository: FakeTutorialRepository
    private lateinit var useCase: ResetTutorialsUseCase

    @Before
    fun setUp() {
        repository = FakeTutorialRepository(
            initialVersions = mapOf(
                firstFlow.key to firstFlow.version,
                secondFlow.key to secondFlow.version,
            ),
        )
        useCase = ResetTutorialsUseCase(repository)
    }

    @Test
    fun `resets only the requested flow when flow is specified`() = runBlocking {
        useCase(firstFlow)

        assertEquals(1, repository.resetFlowCallCount)
        assertEquals(firstFlow.key, repository.lastResetFlowKey)
        assertEquals(0, repository.resetAllCallCount)
        assertEquals(0, repository.observeCompletedVersion(firstFlow.key).first())
        assertEquals(
            secondFlow.version,
            repository.observeCompletedVersion(secondFlow.key).first(),
        )
    }

    @Test
    fun `resets all flows when flow is null`() = runBlocking {
        useCase()

        assertEquals(1, repository.resetAllCallCount)
        assertEquals(0, repository.resetFlowCallCount)
        assertEquals(0, repository.observeCompletedVersion(firstFlow.key).first())
        assertEquals(0, repository.observeCompletedVersion(secondFlow.key).first())
    }
}
