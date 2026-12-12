package com.example.upk.core.domain.tutorial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialSessionKeyTest {

    // ---------- Key validation & isolation ----------

    @Test(expected = IllegalArgumentException::class)
    fun `blank key name throws IllegalArgumentException`() {
        TutorialSessionKey<String>(name = "   ")
    }

    @Test
    fun `distinct keys with the same name do not collide`() {
        val firstKey = TutorialSessionKey<String>(name = "selected_option")
        val secondKey = TutorialSessionKey<Int>(name = "selected_option")

        val snapshot = TutorialSessionSnapshot.Empty
            .withValue(firstKey, "dark")
            .withValue(secondKey, 42)

        assertEquals("dark", snapshot[firstKey])
        assertEquals(42, snapshot[secondKey])
        assertNotEquals(firstKey, secondKey)
    }

    // ---------- Snapshot read, write & removal ----------

    @Test
    fun `empty snapshot returns null or key defaultValue`() {
        val keyWithoutDefault = TutorialSessionKey<String>(name = "token")
        val keyWithDefault = TutorialSessionKey(name = "enabled", defaultValue = false)

        val snapshot = TutorialSessionSnapshot.Empty

        assertTrue(snapshot.isEmpty)
        assertEquals(0, snapshot.size)
        assertNull(snapshot[keyWithoutDefault])
        assertEquals(false, snapshot[keyWithDefault])
        assertFalse(keyWithDefault in snapshot)
    }

    @Test
    fun `withValue stores value and supports get, getOrDefault, and contains`() {
        val key = TutorialSessionKey<String>(name = "theme", defaultValue = "system")

        val snapshot = TutorialSessionSnapshot.Empty.withValue(key, "dark")

        assertFalse(snapshot.isEmpty)
        assertEquals(1, snapshot.size)
        assertTrue(key in snapshot)
        assertEquals("dark", snapshot[key])
        assertEquals("dark", snapshot.getOrDefault(key, "fallback"))
    }

    @Test
    fun `withoutValue removes stored value and falls back to defaultValue`() {
        val keyWithDefault = TutorialSessionKey(name = "step_count", defaultValue = 1)
        val keyWithoutDefault = TutorialSessionKey<String>(name = "note")
        val populated = TutorialSessionSnapshot.Empty
            .withValue(keyWithDefault, 5)
            .withValue(keyWithoutDefault, "saved")

        val cleared = populated.withoutValue(keyWithDefault).withoutValue(keyWithoutDefault)

        assertTrue(cleared.isEmpty)
        assertFalse(keyWithDefault in cleared)
        assertEquals(1, cleared[keyWithDefault])
        assertNull(cleared[keyWithoutDefault])
        assertEquals("fallback", cleared.getOrDefault(keyWithoutDefault, "fallback"))
    }

    @Test
    fun `snapshots with identical entries are equal`() {
        val key = TutorialSessionKey<Int>(name = "amount")

        val first = TutorialSessionSnapshot.Empty.withValue(key, 100)
        val second = TutorialSessionSnapshot.Empty.withValue(key, 100)

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
    }
}
