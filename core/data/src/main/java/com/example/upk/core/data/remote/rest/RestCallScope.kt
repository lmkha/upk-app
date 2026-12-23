package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.network.ApiResponseBody
import okhttp3.ResponseBody
import retrofit2.Response

/**
 * Execution scope that exposes a typed Retrofit API [A] only inside lambda parameters, ensuring
 * every call passes through standardized envelope unwrapping, HTTP error mapping, coroutine
 * cancellation preservation, and IO offloading.
 *
 * Choose the method matching the response shape and required metadata:
 * - [execute]: Default choice when only the unwrapped payload `T` is needed.
 * - [executeForResponse]: When HTTP metadata (headers such as `Location` or `ETag`, status code,
 *   or envelope message) is needed alongside the decoded payload `T`.
 * - [executeNoContent]: When the endpoint succeeds with no response body (e.g., HTTP 204).
 * - [executeRaw]: When the endpoint does not return the standard [ApiResponseBody] JSON envelope
 *   (e.g., file downloads, binary streams, or plain text).
 */
interface RestCallScope<A : Any> {

    /**
     * Executes [request] against the scoped Retrofit API, unwraps the [ApiResponseBody.Success]
     * envelope, and returns the payload `T`.
     *
     * Fails with [com.example.upk.core.common.errors.EmptyResponseBodyException] if a 2xx response
     * contains a `null` body.
     */
    suspend fun <T> execute(
        request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
    ): Result<T>

    /**
     * Executes [request] against the scoped Retrofit API and returns the full [ApiResponse]
     * containing [ApiResponse.data], [ApiResponse.message], [ApiResponse.code], and
     * [ApiResponse.headers].
     *
     * Fails with [com.example.upk.core.common.errors.EmptyResponseBodyException] if a 2xx response
     * contains a `null` body.
     */
    suspend fun <T> executeForResponse(
        request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
    ): Result<ApiResponse<T>>

    /**
     * Executes [request] against the scoped Retrofit API for endpoints that succeed without a
     * response body (e.g., HTTP 204).
     *
     * Non-2xx responses are mapped to [com.example.upk.core.common.network.ApiException],
     * [com.example.upk.core.common.errors.EmptyErrorBodyException], or
     * [com.example.upk.core.common.errors.NonJsonFormatException].
     */
    suspend fun executeNoContent(
        request: suspend (A) -> Response<Unit>,
    ): Result<Unit>

    /**
     * Executes [request] against the scoped Retrofit API and returns the raw Retrofit [Response]
     * without decoding the body as JSON.
     *
     * Non-2xx responses are still parsed into [com.example.upk.core.common.network.ApiException],
     * [com.example.upk.core.common.errors.EmptyErrorBodyException], or
     * [com.example.upk.core.common.errors.NonJsonFormatException], and coroutine cancellation is
     * preserved.
     */
    suspend fun executeRaw(
        request: suspend (A) -> Response<ResponseBody>,
    ): Result<Response<ResponseBody>>
}

internal class RestCallScopeImpl<A : Any>(
    private val api: A,
    private val runner: RestCallRunner,
) : RestCallScope<A> {

    override suspend fun <T> execute(
        request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
    ): Result<T> = runner.execute { request(api) }

    override suspend fun <T> executeForResponse(
        request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
    ): Result<ApiResponse<T>> = runner.executeForResponse { request(api) }

    override suspend fun executeNoContent(
        request: suspend (A) -> Response<Unit>,
    ): Result<Unit> = runner.executeNoContent { request(api) }

    override suspend fun executeRaw(
        request: suspend (A) -> Response<ResponseBody>,
    ): Result<Response<ResponseBody>> = runner.executeRaw { request(api) }
}
