package com.example.upk.auth.data.remote.grpc

import com.example.upk.auth.data.remote.AuthRemoteDataSource
import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.IoDispatcher
import com.example.upk.core.data.remote.grpc.GrpcRemoteDataSource
import com.example.upk.core.grpcproto.auth.v1.AuthServiceGrpcKt
import com.example.upk.core.grpcproto.auth.v1.refreshTokenRequest
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject
import javax.inject.Singleton

/**
 * gRPC implementation of [AuthRemoteDataSource] bound to the unauthenticated channel.
 *
 * Uses the default `null` `TokenRefreshCoordinator` and `retryOnUnauthenticated = false` to
 * avoid Hilt dependency cycles and refresh recursion.
 */
@Singleton
class GrpcAuthRemoteDataSourceImpl @Inject constructor(
    private val authServiceStub: AuthServiceGrpcKt.AuthServiceCoroutineStub,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : GrpcRemoteDataSource(ioDispatcher), AuthRemoteDataSource {

    override suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto> {
        return execute(retryOnUnauthenticated = false) {
            val request = refreshTokenRequest {
                this.refreshToken = refreshToken
            }
            val response = authServiceStub.refreshToken(request)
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
