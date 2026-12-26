package com.example.upk.core.data.remote

import com.example.upk.core.common.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.locks.ReentrantLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.withLock

/**
 * Coordinates access-token refresh across network transports (REST and gRPC) under a single
 * mutual-exclusion lock so concurrent 401 / UNAUTHENTICATED failures trigger at most one
 * [TokenRefresher.refresh] call while persisting tokens via [TokenStore] and routing the refresh
 * to the triggering transport.
 */
@Singleton
class TokenRefreshCoordinator @Inject constructor(
    private val tokenStore: TokenStore,
    private val tokenRefresher: TokenRefresher,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val lock = ReentrantLock()

    /**
     * Returns the currently stored access token so callers can record which token failed
     * before an RPC executes without injecting `TokenStore` directly.
     */
    fun currentAccessToken(): String? = tokenStore.getAccessToken()

    /**
     * Synchronous entry point for blocking callers such as OkHttp's `TokenAuthenticator`.
     *
     * Returns an access token to retry with (either refreshed by an earlier caller or newly
     * refreshed via [transport]), or `null` after clearing stored tokens when the refresh token
     * is missing or refresh fails.
     */
    fun refreshTokenBlocking(
        failedAccessToken: String?,
        transport: AuthTransport,
    ): String? {
        return lock.withLock {
            val currentToken = tokenStore.getAccessToken()
            if (currentToken != null && currentToken != failedAccessToken) {
                return currentToken
            }

            val currentRefreshToken = tokenStore.getRefreshToken()
            if (currentRefreshToken.isNullOrEmpty()) {
                tokenStore.clearTokens()
                return null
            }

            val refreshedTokens = runBlocking {
                tokenRefresher.refresh(
                    refreshToken = currentRefreshToken,
                    transport = transport,
                )
            }.getOrNull()

            if (refreshedTokens == null) {
                tokenStore.clearTokens()
                return null
            }

            tokenStore.saveTokens(
                accessToken = refreshedTokens.accessToken,
                refreshToken = refreshedTokens.refreshToken,
            )
            refreshedTokens.accessToken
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
