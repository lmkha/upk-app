package com.example.upk.auth.data.token

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.RefreshTokenDto

class FakeAuthRemoteDataSource(
    var refreshResult: Result<RefreshTokenDto> = Result.failure(IllegalStateException("Unconfigured")),
) : AuthRemoteDataSource {

    var refreshTokenCallCount: Int = 0
        private set

    var lastRefreshToken: String? = null
        private set

    override suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto> {
        refreshTokenCallCount++
        lastRefreshToken = refreshToken
        return refreshResult
    }
}
