package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.errors.EmptyResponseBodyException
import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.core.data.remote.rest.ApiResponse
import com.example.upk.core.data.remote.rest.RestCallScope
import com.example.upk.core.data.remote.rest.RestServiceClient
import okhttp3.ResponseBody
import retrofit2.Response

internal class FakeRestServiceClient<A : Any>(
    private val api: A,
) : RestServiceClient<A> {

    var authenticatedExecuteCallCount: Int = 0
        private set

    var unauthenticatedExecuteCallCount: Int = 0
        private set

    var executeError: Throwable? = null

    override val authenticated: RestCallScope<A> = RecordingScope {
        authenticatedExecuteCallCount++
    }

    override val unauthenticated: RestCallScope<A> = RecordingScope {
        unauthenticatedExecuteCallCount++
    }

    private inner class RecordingScope(
        private val onExecute: () -> Unit,
    ) : RestCallScope<A> {

        override suspend fun <T> execute(
            request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
        ): Result<T> {
            onExecute()
            return executeForResponse(request).map { it.data }
        }

        override suspend fun <T> executeForResponse(
            request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
        ): Result<ApiResponse<T>> {
            val response = request(api)
            executeError?.let { return Result.failure(it) }

            if (!response.isSuccessful) {
                return Result.failure(IllegalStateException("Unexpected HTTP ${response.code()}"))
            }

            val body = response.body()
                ?: return Result.failure(EmptyResponseBodyException(response.code()))

            return Result.success(
                ApiResponse(
                    data = body.data,
                    message = body.message,
                    code = response.code(),
                    headers = response.headers(),
                ),
            )
        }

        override suspend fun executeNoContent(
            request: suspend (A) -> Response<Unit>,
        ): Result<Unit> {
            throw UnsupportedOperationException("executeNoContent is not used in these tests")
        }

        override suspend fun executeRaw(
            request: suspend (A) -> Response<ResponseBody>,
        ): Result<Response<ResponseBody>> {
            throw UnsupportedOperationException("executeRaw is not used in these tests")
        }
    }
}
