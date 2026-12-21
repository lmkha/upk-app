package com.example.upk.core.remoteconfig.firebase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class FirebaseRemoteConfigProviderTest {

    private lateinit var client: FakeRemoteConfigClient
    private lateinit var crashReporter: FakeCrashReporter
    private lateinit var provider: FirebaseRemoteConfigProvider

    @Before
    fun setUp() {
        client = FakeRemoteConfigClient()
        crashReporter = FakeCrashReporter()
        provider = FirebaseRemoteConfigProvider(
            client = client,
            crashReporter = crashReporter,
        )
    }

    // ---------- fetchAndActivate ----------

    @Test
    fun `fetchAndActivate returns true when client activates new values`() = runBlocking {
        client.fetchResult = true

        val result = provider.fetchAndActivate()

        assertTrue(result)
        assertEquals(1, client.fetchCallCount)
        assertTrue(crashReporter.nonFatalExceptions.isEmpty())
    }

    @Test
    fun `fetchAndActivate returns false when client reports no new values`() = runBlocking {
        client.fetchResult = false

        val result = provider.fetchAndActivate()

        assertFalse(result)
        assertEquals(1, client.fetchCallCount)
        assertTrue(crashReporter.nonFatalExceptions.isEmpty())
    }

    @Test
    fun `fetchAndActivate records non-fatal and returns false when client throws`() = runBlocking {
        val error = IllegalStateException("network timeout")
        client.fetchError = error

        val result = provider.fetchAndActivate()

        assertFalse(result)
        assertEquals(1, crashReporter.nonFatalExceptions.size)
        assertSame(error, crashReporter.nonFatalExceptions.single())
    }

    @Test
    fun `fetchAndActivate rethrows CancellationException without recording non-fatal`() = runBlocking {
        client.fetchError = CancellationException("cancelled")

        try {
            provider.fetchAndActivate()
            fail("Expected CancellationException to be rethrown")
        } catch (_: CancellationException) {
            assertTrue(crashReporter.nonFatalExceptions.isEmpty())
        }
    }

    // ---------- getString ----------

    @Test
    fun `getString returns remote value when key exists`() {
        client.values["app_icon_variant"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            stringValue = "christmas",
        )

        val result = provider.getString(key = "app_icon_variant", defaultValue = "default")

        assertEquals("christmas", result)
    }

    @Test
    fun `getString returns default value when source is STATIC`() {
        client.values["app_icon_variant"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.STATIC,
            stringValue = "christmas",
        )

        val result = provider.getString(key = "app_icon_variant", defaultValue = "default")

        assertEquals("default", result)
    }

    @Test
    fun `getString returns default value when remote value is blank`() {
        client.values["app_icon_variant"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            stringValue = "   ",
        )

        val result = provider.getString(key = "app_icon_variant", defaultValue = "default")

        assertEquals("default", result)
    }

    @Test
    fun `getString records non-fatal and returns default value when client throws`() {
        val error = IllegalStateException("read failed")
        client.getValueError = error

        val result = provider.getString(key = "app_icon_variant", defaultValue = "default")

        assertEquals("default", result)
        assertEquals(1, crashReporter.nonFatalExceptions.size)
        assertSame(error, crashReporter.nonFatalExceptions.single())
    }

    // ---------- getBoolean ----------

    @Test
    fun `getBoolean returns remote value when key exists`() {
        client.values["feature_enabled"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            booleanValue = true,
        )

        val result = provider.getBoolean(key = "feature_enabled", defaultValue = false)

        assertTrue(result)
    }

    @Test
    fun `getBoolean returns default value when source is STATIC`() {
        client.values["feature_enabled"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.STATIC,
            booleanValue = true,
        )

        val result = provider.getBoolean(key = "feature_enabled", defaultValue = false)

        assertFalse(result)
    }

    @Test
    fun `getBoolean records non-fatal and returns default value when value parsing fails`() {
        val error = IllegalArgumentException("invalid boolean")
        client.values["feature_enabled"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            booleanError = error,
        )

        val result = provider.getBoolean(key = "feature_enabled", defaultValue = true)

        assertTrue(result)
        assertEquals(1, crashReporter.nonFatalExceptions.size)
        assertSame(error, crashReporter.nonFatalExceptions.single())
    }

    // ---------- getLong ----------

    @Test
    fun `getLong returns remote value when key exists`() {
        client.values["retry_count"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            longValue = 42L,
        )

        val result = provider.getLong(key = "retry_count", defaultValue = 5L)

        assertEquals(42L, result)
    }

    @Test
    fun `getLong returns default value when source is STATIC`() {
        client.values["retry_count"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.STATIC,
            longValue = 42L,
        )

        val result = provider.getLong(key = "retry_count", defaultValue = 5L)

        assertEquals(5L, result)
    }

    @Test
    fun `getLong records non-fatal and returns default value when value parsing fails`() {
        val error = IllegalArgumentException("invalid long")
        client.values["retry_count"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            longError = error,
        )

        val result = provider.getLong(key = "retry_count", defaultValue = 5L)

        assertEquals(5L, result)
        assertEquals(1, crashReporter.nonFatalExceptions.size)
        assertSame(error, crashReporter.nonFatalExceptions.single())
    }

    // ---------- getDouble ----------

    @Test
    fun `getDouble returns remote value when key exists`() {
        client.values["discount_rate"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            doubleValue = 0.25,
        )

        val result = provider.getDouble(key = "discount_rate", defaultValue = 0.1)

        assertEquals(0.25, result, 0.0)
    }

    @Test
    fun `getDouble returns default value when source is STATIC`() {
        client.values["discount_rate"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.STATIC,
            doubleValue = 0.25,
        )

        val result = provider.getDouble(key = "discount_rate", defaultValue = 0.1)

        assertEquals(0.1, result, 0.0)
    }

    @Test
    fun `getDouble records non-fatal and returns default value when value parsing fails`() {
        val error = IllegalArgumentException("invalid double")
        client.values["discount_rate"] = FakeRemoteConfigValue(
            source = RemoteConfigValueSource.REMOTE,
            doubleError = error,
        )

        val result = provider.getDouble(key = "discount_rate", defaultValue = 0.1)

        assertEquals(0.1, result, 0.0)
        assertEquals(1, crashReporter.nonFatalExceptions.size)
        assertSame(error, crashReporter.nonFatalExceptions.single())
    }
}
