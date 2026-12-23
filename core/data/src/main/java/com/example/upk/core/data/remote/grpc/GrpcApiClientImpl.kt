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
 * Default [GrpcApiClient] implementation that runs every request (including token lookup and
 * synchronous gRPC `ClientInterceptor.start` hooks) on [ioDispatcher] for main-safety.
 *
 * When [tokenRefreshCoordinator] is non-null, `UNAUTHENTICATED` failures trigger a coordinated
 * token refresh over [AuthTransport.GRPC] and retry the request at most once.
 */
internal class GrpcApiClientImpl(
    private val ioDispatcher: CoroutineDispatcher,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator? = null,
    private val errorMapper: GrpcErrorMapper = GrpcErrorMapper,
) : GrpcApiClient {

    override suspend fun <T> execute(
        request: suspend () -> T,
    ): Result<T> = withContext(ioDispatcher) {
        val failedAccessToken = tokenRefreshCoordinator?.currentAccessToken()

        try {
            Result.success(request())
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val grpcError = extractGrpcError(e) ?: return@withContext Result.failure(e)
            val [status, trailers] = grpcError

            if (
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

    override fun <T> executeStream(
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
            val grpcError = extractGrpcError(e) ?: throw e
            val [status, trailers] = grpcError

            if (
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
