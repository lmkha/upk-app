package com.example.upk.core.data.remote.grpc

import com.example.upk.core.common.IoDispatcher
import io.grpc.stub.AbstractStub
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scoped gRPC client that owns an unauthenticated stub of type [S] so callers never hold the raw
 * stub directly. Calls never attach bearer metadata and never trigger token refresh, making this
 * safe for auth endpoints (such as `AuthService.RefreshToken`) without creating Hilt dependency
 * cycles.
 */
interface UnauthenticatedGrpcClient<S : AbstractStub<S>> {

    /**
     * Executes a unary gRPC [request] against the unauthenticated stub and returns its result as
     * a [Result].
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    suspend fun <T> execute(
        request: suspend (S) -> T,
    ): Result<T>

    /**
     * Executes a server-streaming gRPC [request] against the unauthenticated stub as a [Flow].
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    fun <T> executeStream(
        request: (S) -> Flow<T>,
    ): Flow<T>
}

/**
 * Creates [UnauthenticatedGrpcClient] instances without depending on `TokenStore`,
 * `TokenRefresher`, `GrpcAuthInterceptor`, or `TokenRefreshCoordinator`, preventing circular Hilt
 * dependencies for auth services.
 */
@Singleton
class UnauthenticatedGrpcClientFactory @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val runner = GrpcCallRunner(
        ioDispatcher = ioDispatcher,
        tokenRefreshCoordinator = null,
    )

    fun <S : AbstractStub<S>> create(stub: S): UnauthenticatedGrpcClient<S> =
        UnauthenticatedGrpcClientImpl(
            stub = stub,
            runner = runner,
        )
}

internal class UnauthenticatedGrpcClientImpl<S : AbstractStub<S>>(
    private val stub: S,
    private val runner: GrpcCallRunner,
) : UnauthenticatedGrpcClient<S> {

    override suspend fun <T> execute(
        request: suspend (S) -> T,
    ): Result<T> = runner.execute { request(stub) }

    override fun <T> executeStream(
        request: (S) -> Flow<T>,
    ): Flow<T> = runner.executeStream { request(stub) }
}
