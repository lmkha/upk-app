package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.errors.EmptyResponseBodyException
import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.core.data.remote.rest.ApiResponse
import com.example.upk.core.data.remote.rest.RestApiClient
import okhttp3.ResponseBody
import retrofit2.Response

internal class FakeRestApiClient : RestApiClient {

    var executeCallCount: Int = 0
        private set

    var executeError: Throwable? = null

    override suspend fun <T> execute(
        request: suspend () -> Response<ApiResponseBody.Success<T>>,
    ): Result<T> {
        executeCallCount++
        return executeForResponse(request).map { it.data }
    }

    override suspend fun <T> executeForResponse(
        request: suspend () -> Response<ApiResponseBody.Success<T>>,
    ): Result<ApiResponse<T>> {
        val response = request()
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
        request: suspend () -> Response<Unit>,
    ): Result<Unit> {
        throw UnsupportedOperationException("executeNoContent is not used in these tests")
    }

    override suspend fun executeRaw(
        request: suspend () -> Response<ResponseBody>,
    ): Result<Response<ResponseBody>> {
        throw UnsupportedOperationException("executeRaw is not used in these tests")
    }
}
