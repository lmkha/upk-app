package com.example.upk.tutorial.data.local.datastore

import androidx.datastore.core.CorruptionException
import com.example.upk.tutorial.data.TutorialPreferences
import com.example.upk.tutorial.data.tutorialPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class TutorialPreferencesSerializerTest {

    @Test
    fun `defaultValue has empty completed versions map`() {
        val defaultValue = TutorialPreferencesSerializer.defaultValue

        assertTrue(defaultValue.completedVersionsMap.isEmpty())
    }

    @Test
    fun `writeTo and readFrom round trip completed versions`() = runBlocking {
        val original = tutorialPreferences {
            completedVersions.put("player_sandbox", 2)
            completedVersions.put("sound_effects", 1)
        }
        val output = ByteArrayOutputStream()

        TutorialPreferencesSerializer.writeTo(original, output)
        val restored = TutorialPreferencesSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))

        assertEquals(original, restored)
    }

    @Test
    fun `readFrom returns default instance for empty stream`() = runBlocking {
        val restored = TutorialPreferencesSerializer.readFrom(ByteArrayInputStream(ByteArray(0)))

        assertEquals(TutorialPreferences.getDefaultInstance(), restored)
    }

    @Test(expected = CorruptionException::class)
    fun `readFrom throws CorruptionException for invalid proto bytes`(): Unit = runBlocking {
        val corruptedBytes = byteArrayOf(0x0A, 0x7F, 0x01)

        TutorialPreferencesSerializer.readFrom(ByteArrayInputStream(corruptedBytes))
    }
}
