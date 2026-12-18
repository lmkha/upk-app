package com.example.upk.core.remoteconfig.firebase

import android.content.Context
import android.content.pm.ApplicationInfo
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val DEBUG_FETCH_INTERVAL_SECONDS = 60L
private const val RELEASE_FETCH_INTERVAL_SECONDS = 3600L

@Singleton
internal class FirebaseRemoteConfigClient @Inject constructor(
    @ApplicationContext context: Context,
) : RemoteConfigClient {

    private val remoteConfig: FirebaseRemoteConfig = FirebaseRemoteConfig.getInstance()

    init {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val fetchIntervalSeconds = if (isDebuggable) {
            DEBUG_FETCH_INTERVAL_SECONDS
        } else {
            RELEASE_FETCH_INTERVAL_SECONDS
        }
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(fetchIntervalSeconds)
            .build()
        remoteConfig.setConfigSettingsAsync(settings)
    }

    override suspend fun fetchAndActivate(): Boolean = suspendCancellableCoroutine { continuation ->
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            if (!continuation.isActive) return@addOnCompleteListener
            when {
                task.isCanceled -> continuation.cancel()
                task.isSuccessful -> continuation.resume(task.result)
                else -> continuation.resumeWithException(
                    task.exception ?: IllegalStateException(
                        "Firebase Remote Config fetch failed without an exception.",
                    ),
                )
            }
        }
    }

    override fun getValue(key: String): RemoteConfigValue {
        return FirebaseRemoteConfigValueAdapter(remoteConfig.getValue(key))
    }

    private class FirebaseRemoteConfigValueAdapter(
        private val delegate: FirebaseRemoteConfigValue,
    ) : RemoteConfigValue {
        override val source: RemoteConfigValueSource
            get() = when (delegate.source) {
                FirebaseRemoteConfig.VALUE_SOURCE_REMOTE -> RemoteConfigValueSource.REMOTE
                FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT -> RemoteConfigValueSource.DEFAULT
                else -> RemoteConfigValueSource.STATIC
            }

        override fun asString(): String = delegate.asString()

        override fun asBoolean(): Boolean = delegate.asBoolean()

        override fun asLong(): Long = delegate.asLong()

        override fun asDouble(): Double = delegate.asDouble()
    }
}
