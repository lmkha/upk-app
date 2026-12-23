package com.example.upk.payment.data.remote.grpc

import com.example.upk.core.data.remote.grpc.GrpcServiceClient
import io.grpc.stub.AbstractStub
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow

internal class FakeGrpcServiceClient<S : AbstractStub<S>>(
    private val stub: S,
) : GrpcServiceClient<S> {

    var authenticatedExecuteCallCount: Int = 0
        private set

    var unauthenticatedExecuteCallCount: Int = 0
        private set

    var executeError: Throwable? = null

    override suspend fun <T> executeAuthenticated(
        request: suspend (S) -> T,
    ): Result<T> {
        authenticatedExecuteCallCount++
        return runRequest(request)
    }

    override suspend fun <T> executeUnauthenticated(
        request: suspend (S) -> T,
    ): Result<T> {
        unauthenticatedExecuteCallCount++
        return runRequest(request)
    }

    override fun <T> executeStreamAuthenticated(
        request: (S) -> Flow<T>,
    ): Flow<T> {
        throw UnsupportedOperationException("executeStreamAuthenticated is not used in these tests")
    }

    override fun <T> executeStreamUnauthenticated(
        request: (S) -> Flow<T>,
    ): Flow<T> {
        throw UnsupportedOperationException("executeStreamUnauthenticated is not used in these tests")
    }

    private suspend fun <T> runRequest(
        request: suspend (S) -> T,
    ): Result<T> {
        return try {
            val value = request(stub)
            executeError?.let { Result.failure(it) } ?: Result.success(value)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            executeError?.let { Result.failure(it) } ?: Result.failure(e)
        }
    }
}
