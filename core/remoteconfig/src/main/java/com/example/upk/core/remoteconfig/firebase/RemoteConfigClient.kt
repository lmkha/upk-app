package com.example.upk.core.remoteconfig.firebase

internal enum class RemoteConfigValueSource {
    STATIC,
    DEFAULT,
    REMOTE,
}

internal interface RemoteConfigValue {
    val source: RemoteConfigValueSource

    fun asString(): String

    fun asBoolean(): Boolean

    fun asLong(): Long

    fun asDouble(): Double
}

internal interface RemoteConfigClient {
    suspend fun fetchAndActivate(): Boolean

    fun getValue(key: String): RemoteConfigValue
}
