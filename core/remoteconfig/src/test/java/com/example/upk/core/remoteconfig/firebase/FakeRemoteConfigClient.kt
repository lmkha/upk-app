package com.example.upk.core.remoteconfig.firebase

internal class FakeRemoteConfigValue(
    override val source: RemoteConfigValueSource = RemoteConfigValueSource.REMOTE,
    private val stringValue: String = "",
    private val booleanValue: Boolean = false,
    private val longValue: Long = 0L,
    private val doubleValue: Double = 0.0,
    private val stringError: Throwable? = null,
    private val booleanError: Throwable? = null,
    private val longError: Throwable? = null,
    private val doubleError: Throwable? = null,
) : RemoteConfigValue {

    override fun asString(): String {
        stringError?.let { throw it }
        return stringValue
    }

    override fun asBoolean(): Boolean {
        booleanError?.let { throw it }
        return booleanValue
    }

    override fun asLong(): Long {
        longError?.let { throw it }
        return longValue
    }

    override fun asDouble(): Double {
        doubleError?.let { throw it }
        return doubleValue
    }
}

internal class FakeRemoteConfigClient : RemoteConfigClient {

    var fetchResult: Boolean = false
    var fetchError: Throwable? = null
    var getValueError: Throwable? = null
    val values = mutableMapOf<String, RemoteConfigValue>()

    var fetchCallCount: Int = 0
        private set

    override suspend fun fetchAndActivate(): Boolean {
        fetchCallCount += 1
        fetchError?.let { throw it }
        return fetchResult
    }

    override fun getValue(key: String): RemoteConfigValue {
        getValueError?.let { throw it }
        return values[key] ?: FakeRemoteConfigValue(source = RemoteConfigValueSource.STATIC)
    }
}
