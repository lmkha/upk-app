package com.example.upk.auth.data.remote.rest

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.data.remote.rest.RestRemoteDataSource
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * REST implementation of [AuthRemoteDataSource] bound to the unauthenticated Retrofit client.
 */
@Singleton
class RestAuthRemoteDataSourceImpl @Inject constructor(
    private val authApi: AuthApi,
    json: Json,
) : RestRemoteDataSource(json), AuthRemoteDataSource {

    override suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto> {
        return execute { authApi.refreshToken(RefreshTokenRequest(refreshToken)) }
    }
}
