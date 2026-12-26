package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.IoDispatcher
import com.example.upk.core.common.errors.EmptyErrorBodyException
import com.example.upk.core.common.errors.EmptyResponseBodyException
import com.example.upk.core.common.errors.NonJsonFormatException
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.ApiResponseBody
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scoped REST client wrapping a single typed Retrofit API interface [A] bound to either
 * `@AuthenticatedRetrofit` or `@UnauthenticatedRetrofit`. Because feature data sources hold only
 * this client (never the raw Retrofit API interface), every call passes through standardized
 * envelope unwrapping, HTTP error mapping, coroutine cancellation preservation, and IO offloading
 * under a single compile-time auth policy.
 *
 * Choose the method matching the response shape and required metadata:
 * - [execute]: Default choice when only the unwrapped payload `T` is needed.
 * - [executeForResponse]: When HTTP metadata (headers such as `Location` or `ETag`, status code,
 *   or envelope message) is needed alongside the decoded payload `T`.
 * - [executeNoContent]: When the endpoint succeeds with no response body (e.g., HTTP 204).
 * - [executeRaw]: When the endpoint does not return the standard [ApiResponseBody] JSON envelope
 *   (e.g., file downloads, binary streams, or plain text).
 */
interface RestClient<A : Any> {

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

/**
 * Creates [RestClient] instances backed by shared [Json] and IO dispatcher configuration.
 *
 * Callers pass the `@AuthenticatedRetrofit` or `@UnauthenticatedRetrofit` instance into [create]
 * so this factory never depends on auth interceptors or token providers, preventing circular Hilt
 * dependencies for auth services.
 */
@Singleton
class RestClientFactory @Inject constructor(
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    fun <A : Any> create(
        retrofit: Retrofit,
        apiClass: Class<A>,
    ): RestClient<A> = RestClientImpl(
        api = retrofit.create(apiClass),
        json = json,
        ioDispatcher = ioDispatcher,
    )
}

internal class RestClientImpl<A : Any>(
    private val api: A,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
) : RestClient<A> {

    override suspend fun <T> execute(
        request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
    ): Result<T> = executeForResponse(request).map { it.data }

    override suspend fun <T> executeForResponse(
        request: suspend (A) -> Response<ApiResponseBody.Success<T>>,
    ): Result<ApiResponse<T>> = withContext(ioDispatcher) {
        executeChecked { request(api) }.mapCatching { response ->
            val body = response.body()
                ?: throw EmptyResponseBodyException(httpCode = response.code())
            ApiResponse(
                data = body.data,
                message = body.message,
                code = response.code(),
                headers = response.headers(),
            )
        }
    }

    override suspend fun executeNoContent(
        request: suspend (A) -> Response<Unit>,
    ): Result<Unit> = withContext(ioDispatcher) {
        executeChecked { request(api) }.map { }
    }

    override suspend fun executeRaw(
        request: suspend (A) -> Response<ResponseBody>,
    ): Result<Response<ResponseBody>> = withContext(ioDispatcher) {
        executeChecked { request(api) }
    }

    private suspend fun <T> executeChecked(
        request: suspend () -> Response<T>,
    ): Result<Response<T>> {
        return try {
            val response = request()

            if (response.isSuccessful) {
                Result.success(response)
            } else {
                Result.failure(parseError(response))
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Result.failure(e)
        }
    }

    private fun parseError(response: Response<*>): Exception {
        val errorString = response.errorBody()?.string()

        if (errorString.isNullOrBlank()) {
            return EmptyErrorBodyException(
                httpCode = response.code(),
                httpMessage = response.message(),
            )
        }

        return try {
            val errorBody = json.decodeFromString<ApiResponseBody.Failure>(errorString)
            errorBody.toApiException()
        } catch (e: SerializationException) {
            NonJsonFormatException(response.code(), errorString, e)
        }
    }

    private fun ApiResponseBody.Failure.toApiException(): ApiException {
        return ApiException(
            code = this.code,
            message = this.message,
            fieldErrors = this.fieldErrors,
        )
    }
}
