package com.example.upk.core.data.remote

/**
 * Configurable in-memory [TokenRefresher] for unit tests.
 */
class FakeTokenRefresher(
    var refreshResult: Result<RefreshedTokens> = Result.failure(IllegalStateException("Refresh failed")),
    private val onRefresh: (() -> Unit)? = null,
) : TokenRefresher {

    var refreshCallCount = 0
        private set
    var lastRefreshToken: String? = null
        private set

    override suspend fun refresh(refreshToken: String): Result<RefreshedTokens> {
        refreshCallCount++
        lastRefreshToken = refreshToken
        onRefresh?.invoke()
        return refreshResult
    }
}
