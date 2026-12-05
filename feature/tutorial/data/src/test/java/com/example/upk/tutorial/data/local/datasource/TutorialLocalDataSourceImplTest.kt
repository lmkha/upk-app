package com.example.upk.tutorial.data.local.datasource

import com.example.upk.tutorial.data.FakeDataStore
import com.example.upk.tutorial.data.TutorialPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TutorialLocalDataSourceImplTest {

    private lateinit var dataStore: FakeDataStore<TutorialPreferences>
    private lateinit var dataSource: TutorialLocalDataSourceImpl

    @Before
    fun setUp() {
        dataStore = FakeDataStore(TutorialPreferences.getDefaultInstance())
        dataSource = TutorialLocalDataSourceImpl(dataStore)
    }

    @Test
    fun `observeCompletedVersion returns zero when key is absent`() = runBlocking {
        val version = dataSource.observeCompletedVersion("player_sandbox").first()

        assertEquals(0, version)
    }

    @Test
    fun `setCompletedVersion stores version without overwriting other flows`() = runBlocking {
        dataSource.setCompletedVersion("player_sandbox", 1)
        dataSource.setCompletedVersion("sound_effects", 2)

        assertEquals(1, dataSource.observeCompletedVersion("player_sandbox").first())
        assertEquals(2, dataSource.observeCompletedVersion("sound_effects").first())
    }

    @Test
    fun `removeCompletedVersion deletes only the specified flow`() = runBlocking {
        dataSource.setCompletedVersion("player_sandbox", 1)
        dataSource.setCompletedVersion("sound_effects", 2)

        dataSource.removeCompletedVersion("player_sandbox")

        assertEquals(0, dataSource.observeCompletedVersion("player_sandbox").first())
        assertEquals(2, dataSource.observeCompletedVersion("sound_effects").first())
    }

    @Test
    fun `clearCompletedVersions removes all stored versions`() = runBlocking {
        dataSource.setCompletedVersion("player_sandbox", 1)
        dataSource.setCompletedVersion("sound_effects", 2)

        dataSource.clearCompletedVersions()

        assertEquals(0, dataSource.observeCompletedVersion("player_sandbox").first())
        assertEquals(0, dataSource.observeCompletedVersion("sound_effects").first())
    }
}
