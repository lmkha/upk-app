package com.example.upk.core.data.remote.grpc

import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.TokenRefresher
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
 * Runs gRPC calls on [ioDispatcher] with standardized Rich Error Model mapping into
 * [com.example.upk.core.common.network.ApiException] and coroutine cancellation propagation.
 *
 * When both [tokenRefreshCoordinator] and [tokenRefresher] are non-null, `UNAUTHENTICATED`
 * failures trigger a coordinated token refresh via [tokenRefresher] and retry the request at most
 * once (for streaming, only before the first emission).
 */
internal class GrpcCallRunner(
    private val ioDispatcher: CoroutineDispatcher,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator? = null,
    private val tokenRefresher: TokenRefresher? = null,
    private val errorMapper: GrpcErrorMapper = GrpcErrorMapper,
) {

    suspend fun <T> execute(
        request: suspend () -> T,
    ): Result<T> = withContext(ioDispatcher) {
        val failedAccessToken = tokenRefreshCoordinator?.currentAccessToken()

        try {
            Result.success(request())
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()

            if (tokenRefreshCoordinator != null && tokenRefresher != null && isUnauthenticated(e)) {
                val newToken = tokenRefreshCoordinator.refreshToken(
                    failedAccessToken = failedAccessToken,
                    refresher = tokenRefresher,
                )
                if (newToken != null) {
                    return@withContext executeWithoutRetry(request)
                }
            }

            Result.failure(errorMapper.mapOrNull(e) ?: e)
        }
    }

    fun <T> executeStream(
        request: () -> Flow<T>,
    ): Flow<T> = flow {
        val failedAccessToken = tokenRefreshCoordinator?.currentAccessToken()
        var emittedAny = false

        try {
            request().collect { item ->
                emittedAny = true
                emit(item)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()

            if (
                !emittedAny &&
                tokenRefreshCoordinator != null &&
                tokenRefresher != null &&
                isUnauthenticated(e)
            ) {
                val newToken = tokenRefreshCoordinator.refreshToken(
                    failedAccessToken = failedAccessToken,
                    refresher = tokenRefresher,
                )
                if (newToken != null) {
                    try {
                        emitAll(request())
                        return@flow
                    } catch (retryError: Exception) {
                        currentCoroutineContext().ensureActive()
                        throw errorMapper.mapOrNull(retryError) ?: retryError
                    }
                }
            }

            throw errorMapper.mapOrNull(e) ?: e
        }
    }.flowOn(ioDispatcher)

    private suspend fun <T> executeWithoutRetry(
        request: suspend () -> T,
    ): Result<T> {
        return try {
            Result.success(request())
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Result.failure(errorMapper.mapOrNull(e) ?: e)
        }
    }

    private fun isUnauthenticated(throwable: Exception): Boolean = when (throwable) {
        is StatusException -> throwable.status.code == Status.Code.UNAUTHENTICATED
        is StatusRuntimeException -> throwable.status.code == Status.Code.UNAUTHENTICATED
        else -> false
    }
}
