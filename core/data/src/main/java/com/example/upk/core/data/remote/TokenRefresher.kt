package com.example.upk.core.data.remote

import javax.inject.Qualifier

/** Qualifier for the REST-backed [TokenRefresher] used by OkHttp's `TokenAuthenticator`. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RestTokenRefresher

/** Qualifier for the gRPC-backed [TokenRefresher] used by `AuthenticatedGrpcClientFactory`. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GrpcTokenRefresher

/**
 * Token pair returned by a remote refresh call.
 */
data class RefreshedTokens(
    val accessToken: String,
    val refreshToken: String,
)

/**
 * Remote token refresh contract bound per transport via [RestTokenRefresher] or
 * [GrpcTokenRefresher].
 */
interface TokenRefresher {
    suspend fun refresh(refreshToken: String): Result<RefreshedTokens>
}
