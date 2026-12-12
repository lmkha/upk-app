package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.FakeTutorialRepository
import com.example.upk.tutorial.domain.models.TutorialFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ObserveTutorialCompletedUseCaseTest {

    private val sampleFlow = TutorialFlow(key = "sample_flow", version = 1)

    private lateinit var repository: FakeTutorialRepository
    private lateinit var useCase: ObserveTutorialCompletedUseCase

    @Before
    fun setUp() {
        repository = FakeTutorialRepository()
        useCase = ObserveTutorialCompletedUseCase(repository)
    }

    @Test
    fun `emits false when flow has never been completed`() = runBlocking {
        val completed = useCase(sampleFlow).first()

        assertFalse(completed)
    }

    @Test
    fun `emits false when stored version is lower than current flow version`() = runBlocking {
        repository.setCompletedVersion(
            flowKey = sampleFlow.key,
            version = sampleFlow.version - 1,
        )

        val completed = useCase(sampleFlow).first()

        assertFalse(completed)
    }

    @Test
    fun `emits true when stored version matches current flow version`() = runBlocking {
        repository.setCompletedVersion(
            flowKey = sampleFlow.key,
            version = sampleFlow.version,
        )

        val completed = useCase(sampleFlow).first()

        assertTrue(completed)
    }

    @Test
    fun `emits true when stored version exceeds current flow version`() = runBlocking {
        repository.setCompletedVersion(
            flowKey = sampleFlow.key,
            version = sampleFlow.version + 1,
        )

        val completed = useCase(sampleFlow).first()

        assertTrue(completed)
    }
}
