package com.example.upk.auth.data.remote.grpc

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.data.remote.grpc.UnauthenticatedGrpcClient
import com.example.upk.core.grpcproto.auth.v1.AuthServiceGrpcKt
import com.example.upk.core.grpcproto.auth.v1.refreshTokenRequest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * gRPC implementation of [AuthRemoteDataSource] using the shared gRPC channel.
 *
 * Holds only an [UnauthenticatedGrpcClient] (never the raw stub) so calls never attach bearer
 * metadata and cannot create Hilt dependency cycles or refresh recursion.
 */
@Singleton
class GrpcAuthRemoteDataSourceImpl @Inject constructor(
    private val authGrpcClient: UnauthenticatedGrpcClient<AuthServiceGrpcKt.AuthServiceCoroutineStub>,
) : AuthRemoteDataSource {

    override suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto> {
        return authGrpcClient.execute { stub ->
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
