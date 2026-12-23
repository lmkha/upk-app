package com.example.upk.core.data.remote.grpc

import kotlinx.coroutines.flow.Flow

/**
 * Executes gRPC calls with standardized Rich Error Model mapping into
 * [com.example.upk.core.common.network.ApiException], coroutine cancellation handling, and
 * offloading onto the IO dispatcher for main-safety.
 *
 * Inject with the qualifier matching the RPC authentication requirement:
 * - [AuthenticatedGrpcApiClient]: For authenticated RPCs. Automatically refreshes the access token
 *   and retries at most once on `UNAUTHENTICATED` (for streaming, only before the first emission).
 * - [UnauthenticatedGrpcApiClient]: For unauthenticated RPCs (such as token refresh itself).
 *   Never triggers token refresh, preventing refresh recursion and Hilt dependency cycles.
 */
interface GrpcApiClient {

    /**
     * Executes a unary gRPC [request] and returns its result as a [Result].
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    suspend fun <T> execute(
        request: suspend () -> T,
    ): Result<T>

    /**
     * Executes a server-streaming gRPC [request] as a [Flow].
     *
     * gRPC status failures are mapped to [com.example.upk.core.common.network.ApiException];
     * non-gRPC exceptions are preserved, and active coroutine cancellation is rethrown.
     */
    fun <T> executeStream(
        request: () -> Flow<T>,
    ): Flow<T>
}
