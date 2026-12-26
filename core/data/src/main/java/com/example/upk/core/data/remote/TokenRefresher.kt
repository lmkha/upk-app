package com.example.upk.core.data.remote

/**
 * Token pair returned by a remote refresh call.
 */
data class RefreshedTokens(
    val accessToken: String,
    val refreshToken: String,
)

/**
 * Remote token refresh contract that routes a refresh request over the triggering [AuthTransport].
 */
interface TokenRefresher {
    suspend fun refresh(
        refreshToken: String,
        transport: AuthTransport,
    ): Result<RefreshedTokens>
}
