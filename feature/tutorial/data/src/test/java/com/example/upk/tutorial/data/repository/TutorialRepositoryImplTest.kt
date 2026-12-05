package com.example.upk.tutorial.data.repository

import com.example.upk.tutorial.data.local.datasource.FakeTutorialLocalDataSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TutorialRepositoryImplTest {

    private lateinit var localDataSource: FakeTutorialLocalDataSource
    private lateinit var repository: TutorialRepositoryImpl

    @Before
    fun setUp() {
        localDataSource = FakeTutorialLocalDataSource()
        repository = TutorialRepositoryImpl(localDataSource)
    }

    @Test
    fun `observeCompletedVersion returns zero when flow has not been completed`() = runBlocking {
        val version = repository.observeCompletedVersion("player_sandbox").first()

        assertEquals(0, version)
    }

    @Test
    fun `markCompleted trims flow key before persisting`() = runBlocking {
        repository.markCompleted("  player_sandbox  ", 2)

        assertEquals(1, localDataSource.setCallCount)
        assertEquals("player_sandbox", localDataSource.lastSetFlowKey)
        assertEquals(2, localDataSource.lastSetVersion)
        assertEquals(2, repository.observeCompletedVersion("player_sandbox").first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `markCompleted throws when flow key is blank`(): Unit = runBlocking {
        repository.markCompleted("   ", 1)
    }

    @Test
    fun `resetFlow trims key and removes only target flow`() = runBlocking {
        repository.markCompleted("player_sandbox", 1)
        repository.markCompleted("sound_effects", 1)

        repository.resetFlow(" player_sandbox ")

        assertEquals(1, localDataSource.removeCallCount)
        assertEquals("player_sandbox", localDataSource.lastRemovedFlowKey)
        assertEquals(0, repository.observeCompletedVersion("player_sandbox").first())
        assertEquals(1, repository.observeCompletedVersion("sound_effects").first())
    }

    @Test
    fun `resetFlow ignores blank key`() = runBlocking {
        repository.resetFlow("   ")

        assertEquals(0, localDataSource.removeCallCount)
    }

    @Test
    fun `resetAll clears all stored versions`() = runBlocking {
        repository.markCompleted("player_sandbox", 1)
        repository.markCompleted("sound_effects", 1)

        repository.resetAll()

        assertEquals(1, localDataSource.clearCallCount)
        assertEquals(0, repository.observeCompletedVersion("player_sandbox").first())
        assertEquals(0, repository.observeCompletedVersion("sound_effects").first())
    }
}
