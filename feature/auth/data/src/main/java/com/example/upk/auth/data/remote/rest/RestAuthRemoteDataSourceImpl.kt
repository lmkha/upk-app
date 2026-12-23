package com.example.upk.auth.data.remote.rest

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.data.remote.rest.UnauthenticatedRestClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * REST implementation of [AuthRemoteDataSource] bound to the unauthenticated Retrofit client.
 */
@Singleton
class RestAuthRemoteDataSourceImpl @Inject constructor(
    private val authRestClient: UnauthenticatedRestClient<AuthApi>,
) : AuthRemoteDataSource {

    override suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto> {
        return authRestClient.execute { api ->
            api.refreshToken(RefreshTokenRequest(refreshToken))
        }
    }
}
