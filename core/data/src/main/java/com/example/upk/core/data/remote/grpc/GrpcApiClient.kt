package com.example.upk.core.data.remote.grpc

import io.grpc.stub.AbstractStub
import kotlinx.coroutines.flow.Flow

/**
 * Executes gRPC calls with standardized Rich Error Model mapping into
 * [com.example.upk.core.common.network.ApiException], coroutine cancellation handling, and
 * offloading onto the IO dispatcher for main-safety.
 *
 * Inject with the qualifier matching the RPC authentication requirement:
 * - [AuthenticatedGrpcApiClient]: For authenticated RPCs. Attaches `GrpcAuthInterceptor` to the
 *   passed stub, automatically refreshes the access token, and retries at most once on
 *   `UNAUTHENTICATED` (for streaming, only before the first emission).
 * - [UnauthenticatedGrpcApiClient]: For unauthenticated RPCs (such as token refresh itself or
 *   public RPCs sharing a stub). Leaves the passed stub without bearer metadata and never triggers
 *   token refresh, preventing stale-token failures, refresh recursion, and Hilt dependency cycles.
 *
 * Always invoke RPC methods on the stub parameter passed into `request` rather than referencing
 * the original stub field directly.
 */
interface GrpcApiClient {

    /**
     * Executes a unary gRPC [request] using [stub] (prepared for this client's auth policy) and
     * returns its result as a [Result].
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    suspend fun <S : AbstractStub<S>, T> execute(
        stub: S,
        request: suspend (S) -> T,
    ): Result<T>

    /**
     * Executes a server-streaming gRPC [request] using [stub] (prepared for this client's auth
     * policy) as a [Flow].
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    fun <S : AbstractStub<S>, T> executeStream(
        stub: S,
        request: (S) -> Flow<T>,
    ): Flow<T>
}
