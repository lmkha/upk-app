package com.example.upk.appicon.data

import com.example.upk.core.remoteconfig.RemoteConfigProvider

internal class FakeRemoteConfigProvider : RemoteConfigProvider {

    var fetchResult: Boolean = true
    val stringValues = mutableMapOf<String, String>()
    val callOrder = mutableListOf<String>()

    var fetchCallCount: Int = 0
        private set

    var lastRequestedStringKey: String? = null
        private set

    var lastRequestedStringDefault: String? = null
        private set

    override suspend fun fetchAndActivate(): Boolean {
        fetchCallCount += 1
        callOrder += "fetchAndActivate"
        return fetchResult
    }

    override fun getString(key: String, defaultValue: String): String {
        callOrder += "getString:$key"
        lastRequestedStringKey = key
        lastRequestedStringDefault = defaultValue
        return stringValues[key] ?: defaultValue
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = defaultValue

    override fun getLong(key: String, defaultValue: Long): Long = defaultValue

    override fun getDouble(key: String, defaultValue: Double): Double = defaultValue
}
