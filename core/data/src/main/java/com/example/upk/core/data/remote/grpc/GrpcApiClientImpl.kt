package com.example.upk.core.data.remote.grpc

import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import io.grpc.ClientInterceptor
import io.grpc.Status
import io.grpc.StatusException
import io.grpc.StatusRuntimeException
import io.grpc.stub.AbstractStub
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
 * When [authInterceptor] is non-null, it is attached to the passed stub per call via
 * `stub.withInterceptors(...)`. When [tokenRefreshCoordinator] is non-null, `UNAUTHENTICATED`
 * failures trigger a coordinated token refresh over [AuthTransport.GRPC] and retry the request
 * at most once.
 */
internal class GrpcApiClientImpl(
    private val ioDispatcher: CoroutineDispatcher,
    private val authInterceptor: ClientInterceptor? = null,
    private val tokenRefreshCoordinator: TokenRefreshCoordinator? = null,
    private val errorMapper: GrpcErrorMapper = GrpcErrorMapper,
) : GrpcApiClient {

    override suspend fun <S : AbstractStub<S>, T> execute(
        stub: S,
        request: suspend (S) -> T,
    ): Result<T> = withContext(ioDispatcher) {
        val effectiveStub = prepareStub(stub)
        val failedAccessToken = tokenRefreshCoordinator?.currentAccessToken()

        try {
            Result.success(request(effectiveStub))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()

            if (tokenRefreshCoordinator != null && isUnauthenticated(e)) {
                val newToken = tokenRefreshCoordinator.refreshToken(
                    failedAccessToken = failedAccessToken,
                    transport = AuthTransport.GRPC,
                )
                if (newToken != null) {
                    return@withContext executeWithoutRetry(effectiveStub, request)
                }
            }

            Result.failure(errorMapper.mapOrNull(e) ?: e)
        }
    }

    override fun <S : AbstractStub<S>, T> executeStream(
        stub: S,
        request: (S) -> Flow<T>,
    ): Flow<T> = flow {
        val effectiveStub = prepareStub(stub)
        val failedAccessToken = tokenRefreshCoordinator?.currentAccessToken()
        var emittedAny = false

        try {
            request(effectiveStub).collect { item ->
                emittedAny = true
                emit(item)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()

            if (
                !emittedAny &&
                tokenRefreshCoordinator != null &&
                isUnauthenticated(e)
            ) {
                val newToken = tokenRefreshCoordinator.refreshToken(
                    failedAccessToken = failedAccessToken,
                    transport = AuthTransport.GRPC,
                )
                if (newToken != null) {
                    try {
                        emitAll(request(effectiveStub))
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

    private fun <S : AbstractStub<S>> prepareStub(stub: S): S =
        if (authInterceptor != null) stub.withInterceptors(authInterceptor) else stub

    private suspend fun <S : AbstractStub<S>, T> executeWithoutRetry(
        stub: S,
        request: suspend (S) -> T,
    ): Result<T> {
        return try {
            Result.success(request(stub))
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
