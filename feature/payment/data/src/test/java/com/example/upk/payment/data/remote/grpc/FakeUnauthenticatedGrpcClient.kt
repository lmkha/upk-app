package com.example.upk.payment.data.remote.grpc

import com.example.upk.core.data.remote.grpc.UnauthenticatedGrpcClient
import io.grpc.stub.AbstractStub
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow

internal class FakeUnauthenticatedGrpcClient<S : AbstractStub<S>>(
    private val stub: S,
) : UnauthenticatedGrpcClient<S> {

    var executeCallCount: Int = 0
        private set

    var executeError: Throwable? = null

    override suspend fun <T> execute(
        request: suspend (S) -> T,
    ): Result<T> {
        executeCallCount++
        return try {
            val value = request(stub)
            executeError?.let { Result.failure(it) } ?: Result.success(value)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            executeError?.let { Result.failure(it) } ?: Result.failure(e)
        }
    }

    override fun <T> executeStream(
        request: (S) -> Flow<T>,
    ): Flow<T> {
        throw UnsupportedOperationException("executeStream is not used in these tests")
    }
}
