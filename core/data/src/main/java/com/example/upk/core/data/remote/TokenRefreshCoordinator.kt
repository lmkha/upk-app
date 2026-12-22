package com.example.upk.core.data.remote

import com.example.upk.core.common.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.locks.ReentrantLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.withLock

/**
 * Coordinates access-token refresh across network transports (REST and gRPC) under a single
 * mutual-exclusion lock so concurrent 401 / UNAUTHENTICATED failures trigger at most one
 * [TokenProvider.refreshToken] call while still routing the refresh to the triggering transport.
 */
@Singleton
class TokenRefreshCoordinator @Inject constructor(
    private val tokenProvider: TokenProvider,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val lock = ReentrantLock()

    /**
     * Returns the currently stored access token so callers can record which token failed
     * before an RPC executes without injecting `TokenProvider` directly.
     */
    fun currentAccessToken(): String? = tokenProvider.getAccessToken()

    /**
     * Synchronous entry point for blocking callers such as OkHttp's `TokenAuthenticator`.
     *
     * Returns an access token to retry with (either refreshed by an earlier caller or newly
     * refreshed via [transport]), or `null` after clearing stored tokens when refresh fails.
     */
    fun refreshTokenBlocking(
        failedAccessToken: String?,
        transport: AuthTransport,
    ): String? {
        return lock.withLock {
            val currentToken = tokenProvider.getAccessToken()
            val newToken = if (currentToken != null && currentToken != failedAccessToken) {
                currentToken
            } else {
                tokenProvider.refreshToken(transport)
            }

            if (newToken == null) {
                tokenProvider.clearTokens()
                return null
            }

            newToken
        }
    }

    /**
     * Suspending entry point for coroutine callers such as gRPC data sources.
     * Executes the blocking refresh lock on [ioDispatcher] to avoid blocking caller threads.
     */
    suspend fun refreshToken(
        failedAccessToken: String?,
        transport: AuthTransport,
    ): String? {
        return withContext(ioDispatcher) {
            refreshTokenBlocking(failedAccessToken, transport)
        }
    }
}
