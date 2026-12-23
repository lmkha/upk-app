package com.example.upk.core.data.remote.grpc

import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import io.grpc.Metadata
import io.grpc.Status
import io.grpc.StatusException
import io.grpc.StatusRuntimeException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Base class for gRPC remote data sources that standardizes Rich Error Model mapping,
 * single-retry access-token refresh on `UNAUTHENTICATED`, coroutine cancellation handling, and
 * offloading execution (including token lookup and synchronous gRPC `ClientInterceptor.start`
 * hooks) onto [ioDispatcher] for main-safety.
 *
 * Pass `tokenRefreshCoordinator = null` for unauthenticated data sources (such as the auth
 * refresh service itself) to prevent refresh recursion and Hilt dependency cycles.
 */
abstract class GrpcRemoteDataSource(
    private val ioDispatcher: CoroutineDispatcher,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator? = null,
    private val errorMapper: GrpcErrorMapper = GrpcErrorMapper,
) {

    /**
     * Executes a unary gRPC [request] and returns its result as a [Result].
     *
     * When [retryOnUnauthenticated] is `true` and the server responds with
     * [Status.Code.UNAUTHENTICATED], this coordinates a token refresh via [tokenRefreshCoordinator]
     * and retries [request] at most once.
     */
    protected suspend fun <T> execute(
        retryOnUnauthenticated: Boolean = true,
        request: suspend () -> T,
    ): Result<T> = withContext(ioDispatcher) {
        val failedAccessToken = if (retryOnUnauthenticated) {
            tokenRefreshCoordinator?.currentAccessToken()
        } else {
            null
        }

        try {
            Result.success(request())
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val grpcError = extractGrpcError(e) ?: return@withContext Result.failure(e)
            val [status, trailers] = grpcError

            if (
                retryOnUnauthenticated &&
                status.code == Status.Code.UNAUTHENTICATED &&
                tokenRefreshCoordinator != null
            ) {
                val newToken = tokenRefreshCoordinator.refreshToken(
                    failedAccessToken = failedAccessToken,
                    transport = AuthTransport.GRPC,
                )
                if (newToken != null) {
                    return@withContext executeWithoutRetry(request)
                }
            }

            Result.failure(errorMapper.map(status, trailers))
        }
    }

    /**
     * Executes a server-streaming gRPC [request], mapping gRPC failures to
     * [com.example.upk.core.common.network.ApiException].
     *
     * When [retryOnUnauthenticated] is `true` and [Status.Code.UNAUTHENTICATED] occurs before any
     * item has been emitted, this coordinates a token refresh and retries the stream at most once.
     */
    protected fun <T> executeStream(
        retryOnUnauthenticated: Boolean = true,
        request: () -> Flow<T>,
    ): Flow<T> = flow {
        val failedAccessToken = if (retryOnUnauthenticated) {
            tokenRefreshCoordinator?.currentAccessToken()
        } else {
            null
        }
        var emittedAny = false

        try {
            request().collect { item ->
                emittedAny = true
                emit(item)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val grpcError = extractGrpcError(e) ?: throw e
            val [status, trailers] = grpcError

            if (
                retryOnUnauthenticated &&
                !emittedAny &&
                status.code == Status.Code.UNAUTHENTICATED &&
                tokenRefreshCoordinator != null
            ) {
                val newToken = tokenRefreshCoordinator.refreshToken(
                    failedAccessToken = failedAccessToken,
                    transport = AuthTransport.GRPC,
                )
                if (newToken != null) {
                    try {
                        emitAll(request())
                        return@flow
                    } catch (retryError: Exception) {
                        currentCoroutineContext().ensureActive()
                        val retryGrpcError = extractGrpcError(retryError) ?: throw retryError
                        throw errorMapper.map(retryGrpcError.first, retryGrpcError.second)
                    }
                }
            }

            throw errorMapper.map(status, trailers)
        }
    }.flowOn(ioDispatcher)

    private suspend fun <T> executeWithoutRetry(
        request: suspend () -> T,
    ): Result<T> {
        return try {
            Result.success(request())
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val grpcError = extractGrpcError(e) ?: return Result.failure(e)
            Result.failure(errorMapper.map(grpcError.first, grpcError.second))
        }
    }

    private fun extractGrpcError(throwable: Exception): Pair<Status, Metadata?>? = when (throwable) {
        is StatusException -> throwable.status to throwable.trailers
        is StatusRuntimeException -> throwable.status to throwable.trailers
        else -> null
    }
}
