package com.example.upk.core.data.remote.grpc

import com.example.upk.core.common.IoDispatcher
import com.example.upk.core.data.remote.GrpcTokenRefresher
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.TokenRefresher
import com.example.upk.core.data.remote.grpc.interceptor.GrpcAuthInterceptor
import io.grpc.ClientInterceptor
import io.grpc.stub.AbstractStub
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scoped gRPC client that owns an authenticated stub of type [S] (pre-built with
 * [GrpcAuthInterceptor]) so callers never hold the raw stub directly. Every call attaches bearer
 * metadata and automatically refreshes and retries at most once on `UNAUTHENTICATED`.
 */
interface AuthenticatedGrpcClient<S : AbstractStub<S>> {

    /**
     * Executes a unary gRPC [request] against the authenticated stub, refreshing the access token
     * and retrying at most once on `UNAUTHENTICATED`.
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    suspend fun <T> execute(
        request: suspend (S) -> T,
    ): Result<T>

    /**
     * Executes a server-streaming gRPC [request] against the authenticated stub, refreshing and
     * retrying at most once on `UNAUTHENTICATED` before the first emission.
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    fun <T> executeStream(
        request: (S) -> Flow<T>,
    ): Flow<T>
}

/**
 * Creates [AuthenticatedGrpcClient] instances backed by shared IO dispatcher, auth interceptor,
 * and token refresh dependencies.
 */
@Singleton
class AuthenticatedGrpcClientFactory @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val authInterceptor: GrpcAuthInterceptor,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator,
    @GrpcTokenRefresher private val tokenRefresher: TokenRefresher,
) {
    fun <S : AbstractStub<S>> create(stub: S): AuthenticatedGrpcClient<S> =
        AuthenticatedGrpcClientImpl(
            rawStub = stub,
            authInterceptor = authInterceptor,
            ioDispatcher = ioDispatcher,
            tokenRefreshCoordinator = tokenRefreshCoordinator,
            tokenRefresher = tokenRefresher,
        )
}

internal class AuthenticatedGrpcClientImpl<S : AbstractStub<S>>(
    rawStub: S,
    authInterceptor: ClientInterceptor,
    private val ioDispatcher: CoroutineDispatcher,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator,
    private val tokenRefresher: TokenRefresher,
) : AuthenticatedGrpcClient<S> {

    private val authenticatedStub: S = rawStub.withInterceptors(authInterceptor)

    override suspend fun <T> execute(
        request: suspend (S) -> T,
    ): Result<T> = executeGrpcUnary(
        ioDispatcher = ioDispatcher,
        tokenRefreshCoordinator = tokenRefreshCoordinator,
        tokenRefresher = tokenRefresher,
    ) { request(authenticatedStub) }

    override fun <T> executeStream(
        request: (S) -> Flow<T>,
    ): Flow<T> = executeGrpcStream(
        ioDispatcher = ioDispatcher,
        tokenRefreshCoordinator = tokenRefreshCoordinator,
        tokenRefresher = tokenRefresher,
    ) { request(authenticatedStub) }
}
