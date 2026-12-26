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
 * Scoped gRPC client that owns a service stub of type [S] and pre-builds an authenticated variant
 * with `GrpcAuthInterceptor`. Because feature data sources hold only this client (never the raw
 * stub), callers cannot accidentally invoke an RPC with the wrong authentication policy at
 * compile time.
 */
interface GrpcServiceClient<S : AbstractStub<S>> {

    /**
     * Executes a unary gRPC [request] with bearer-token attachment, automatically refreshing the
     * access token and retrying at most once on `UNAUTHENTICATED`.
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    suspend fun <T> executeAuthenticated(
        request: suspend (S) -> T,
    ): Result<T>

    /**
     * Executes a unary gRPC [request] without bearer-token attachment and without token refresh.
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    suspend fun <T> executeUnauthenticated(
        request: suspend (S) -> T,
    ): Result<T>

    /**
     * Executes a server-streaming gRPC [request] with bearer-token attachment, refreshing and
     * retrying at most once on `UNAUTHENTICATED` before the first emission.
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    fun <T> executeStreamAuthenticated(
        request: (S) -> Flow<T>,
    ): Flow<T>

    /**
     * Executes a server-streaming gRPC [request] without bearer-token attachment and without
     * token refresh.
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    fun <T> executeStreamUnauthenticated(
        request: (S) -> Flow<T>,
    ): Flow<T>
}

/**
 * Creates [GrpcServiceClient] instances backed by shared authenticated and unauthenticated
 * execution runners.
 */
@Singleton
class GrpcServiceClientFactory @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val authInterceptor: GrpcAuthInterceptor,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator,
    @GrpcTokenRefresher private val tokenRefresher: TokenRefresher,
) {
    private val authenticatedRunner = GrpcCallRunner(
        ioDispatcher = ioDispatcher,
        tokenRefreshCoordinator = tokenRefreshCoordinator,
        tokenRefresher = tokenRefresher,
    )
    private val unauthenticatedRunner = GrpcCallRunner(
        ioDispatcher = ioDispatcher,
        tokenRefreshCoordinator = null,
        tokenRefresher = null,
    )

    fun <S : AbstractStub<S>> create(stub: S): GrpcServiceClient<S> =
        GrpcServiceClientImpl(
            rawStub = stub,
            authInterceptor = authInterceptor,
            authenticatedRunner = authenticatedRunner,
            unauthenticatedRunner = unauthenticatedRunner,
        )
}

internal class GrpcServiceClientImpl<S : AbstractStub<S>>(
    private val rawStub: S,
    authInterceptor: ClientInterceptor,
    private val authenticatedRunner: GrpcCallRunner,
    private val unauthenticatedRunner: GrpcCallRunner,
) : GrpcServiceClient<S> {

    private val authenticatedStub: S = rawStub.withInterceptors(authInterceptor)

    override suspend fun <T> executeAuthenticated(
        request: suspend (S) -> T,
    ): Result<T> = authenticatedRunner.execute { request(authenticatedStub) }

    override suspend fun <T> executeUnauthenticated(
        request: suspend (S) -> T,
    ): Result<T> = unauthenticatedRunner.execute { request(rawStub) }

    override fun <T> executeStreamAuthenticated(
        request: (S) -> Flow<T>,
    ): Flow<T> = authenticatedRunner.executeStream { request(authenticatedStub) }

    override fun <T> executeStreamUnauthenticated(
        request: (S) -> Flow<T>,
    ): Flow<T> = unauthenticatedRunner.executeStream { request(rawStub) }
}
