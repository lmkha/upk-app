package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.network.ApiResponseBody
import okhttp3.ResponseBody
import retrofit2.Response

/**
 * Executes typed Retrofit API calls with standardized envelope unwrapping, HTTP error mapping,
 * coroutine cancellation handling, and offloading onto the IO dispatcher for main-safety.
 *
 * Choose the method matching the response shape and required metadata:
 * - [execute]: Default choice when only the unwrapped payload `T` is needed.
 * - [executeForResponse]: When HTTP metadata (headers such as `Location` or `ETag`, status code,
 *   or envelope message) is needed alongside the decoded payload `T`.
 * - [executeNoContent]: When the endpoint succeeds with no response body (e.g., HTTP 204).
 * - [executeRaw]: When the endpoint does not return the standard [ApiResponseBody] JSON envelope
 *   (e.g., file downloads, binary streams, or plain text).
 */
interface RestApiClient {

    /**
     * Executes [request], unwraps the [ApiResponseBody.Success] envelope, and returns the payload
     * [T].
     *
     * Fails with [com.example.upk.core.common.errors.EmptyResponseBodyException] if a 2xx response
     * contains a `null` body.
     */
    suspend fun <T> execute(
        request: suspend () -> Response<ApiResponseBody.Success<T>>,
    ): Result<T>

    /**
     * Executes [request] and returns the full [ApiResponse] containing [ApiResponse.data],
     * [ApiResponse.message], [ApiResponse.code], and [ApiResponse.headers].
     *
     * Fails with [com.example.upk.core.common.errors.EmptyResponseBodyException] if a 2xx response
     * contains a `null` body.
     */
    suspend fun <T> executeForResponse(
        request: suspend () -> Response<ApiResponseBody.Success<T>>,
    ): Result<ApiResponse<T>>

    /**
     * Executes [request] for endpoints that succeed without a response body (e.g., HTTP 204).
     *
     * Non-2xx responses are mapped to [com.example.upk.core.common.network.ApiException],
     * [com.example.upk.core.common.errors.EmptyErrorBodyException], or
     * [com.example.upk.core.common.errors.NonJsonFormatException].
     */
    suspend fun executeNoContent(
        request: suspend () -> Response<Unit>,
    ): Result<Unit>

    /**
     * Executes [request] and returns the raw Retrofit [Response] without decoding the body as JSON.
     *
     * Non-2xx responses are still parsed into [com.example.upk.core.common.network.ApiException],
     * [com.example.upk.core.common.errors.EmptyErrorBodyException], or
     * [com.example.upk.core.common.errors.NonJsonFormatException], and coroutine cancellation is
     * preserved.
     */
    suspend fun executeRaw(
        request: suspend () -> Response<ResponseBody>,
    ): Result<Response<ResponseBody>>
}
