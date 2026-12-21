package com.example.upk.core.remoteconfig.firebase

import com.example.upk.core.crashlytics.CrashReporter
import com.example.upk.core.remoteconfig.RemoteConfigProvider
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class FirebaseRemoteConfigProvider @Inject constructor(
    private val client: RemoteConfigClient,
    private val crashReporter: CrashReporter,
) : RemoteConfigProvider {

    override suspend fun fetchAndActivate(): Boolean {
        return try {
            client.fetchAndActivate()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            crashReporter.recordNonFatal(exception)
            false
        }
    }

    override fun getString(key: String, defaultValue: String): String {
        return readOrDefault(key, defaultValue) { value ->
            value.asString().ifBlank { defaultValue }
        }
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        return readOrDefault(key, defaultValue) { value ->
            value.asBoolean()
        }
    }

    override fun getLong(key: String, defaultValue: Long): Long {
        return readOrDefault(key, defaultValue) { value ->
            value.asLong()
        }
    }

    override fun getDouble(key: String, defaultValue: Double): Double {
        return readOrDefault(key, defaultValue) { value ->
            value.asDouble()
        }
    }

    private inline fun <T> readOrDefault(
        key: String,
        defaultValue: T,
        transform: (RemoteConfigValue) -> T,
    ): T {
        return try {
            val value = client.getValue(key)
            if (value.source == RemoteConfigValueSource.STATIC) {
                return defaultValue
            }
            transform(value)
        } catch (exception: Exception) {
            crashReporter.recordNonFatal(exception)
            defaultValue
        }
    }
}
