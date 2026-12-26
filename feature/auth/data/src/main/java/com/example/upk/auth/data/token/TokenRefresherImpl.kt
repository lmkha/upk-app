package com.example.upk.auth.data.token

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.GrpcAuthRemote
import com.example.upk.auth.data.remote.RestAuthRemote
import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.RefreshedTokens
import com.example.upk.core.data.remote.TokenRefresher
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes remote token refresh requests to the REST or gRPC [AuthRemoteDataSource] matching the
 * triggering [AuthTransport].
 */
@Singleton
class TokenRefresherImpl @Inject constructor(
    @RestAuthRemote private val restAuthRemoteDataSource: AuthRemoteDataSource,
    @GrpcAuthRemote private val grpcAuthRemoteDataSource: AuthRemoteDataSource,
) : TokenRefresher {

    override suspend fun refresh(
        refreshToken: String,
        transport: AuthTransport,
    ): Result<RefreshedTokens> {
        val remoteDataSource = when (transport) {
            AuthTransport.REST -> restAuthRemoteDataSource
            AuthTransport.GRPC -> grpcAuthRemoteDataSource
        }

        return remoteDataSource.refreshToken(refreshToken).map { dto ->
            RefreshedTokens(
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken,
            )
        }
    }
}
