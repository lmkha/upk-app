package com.example.upk.auth.data.token

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.core.data.remote.RefreshedTokens
import com.example.upk.core.data.remote.TokenRefresher

/**
 * Adapts a transport-specific [AuthRemoteDataSource] into a [TokenRefresher].
 */
class TokenRefresherImpl(
    private val authRemoteDataSource: AuthRemoteDataSource,
) : TokenRefresher {

    override suspend fun refresh(refreshToken: String): Result<RefreshedTokens> {
        return authRemoteDataSource.refreshToken(refreshToken).map { dto ->
            RefreshedTokens(
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken,
            )
        }
    }
}
