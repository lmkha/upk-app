package com.example.upk.auth.data.remote.grpc

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.data.remote.grpc.GrpcApiClient
import com.example.upk.core.data.remote.grpc.UnauthenticatedGrpcApiClient
import com.example.upk.core.grpcproto.auth.v1.AuthServiceGrpcKt
import com.example.upk.core.grpcproto.auth.v1.refreshTokenRequest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * gRPC implementation of [AuthRemoteDataSource] using the shared gRPC channel.
 *
 * Delegates execution to [GrpcApiClient] qualified with [UnauthenticatedGrpcApiClient] to avoid
 * Hilt dependency cycles and refresh recursion.
 */
@Singleton
class GrpcAuthRemoteDataSourceImpl @Inject constructor(
    private val authServiceStub: AuthServiceGrpcKt.AuthServiceCoroutineStub,
    @UnauthenticatedGrpcApiClient private val grpcApiClient: GrpcApiClient,
) : AuthRemoteDataSource {

    override suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto> {
        return grpcApiClient.execute(authServiceStub) { stub ->
            val request = refreshTokenRequest {
                this.refreshToken = refreshToken
            }
            val response = stub.refreshToken(request)
            check(response.accessToken.isNotBlank() && response.refreshToken.isNotBlank()) {
                "RefreshToken response contained blank tokens"
            }
            RefreshTokenDto(
                accessToken = response.accessToken,
                refreshToken = response.refreshToken,
            )
        }
    }
}
