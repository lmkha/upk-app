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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default [RestApiClient] implementation that runs every request and error-body decode on
 * [ioDispatcher] while keeping JSON decoding and error mapping encapsulated from feature modules.
 */
@Singleton
internal class RestApiClientImpl @Inject constructor(
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RestApiClient {

    override suspend fun <T> execute(
        request: suspend () -> Response<ApiResponseBody.Success<T>>,
    ): Result<T> = executeForResponse(request).map { it.data }

    override suspend fun <T> executeForResponse(
        request: suspend () -> Response<ApiResponseBody.Success<T>>,
    ): Result<ApiResponse<T>> = withContext(ioDispatcher) {
        executeChecked(request).mapCatching { response ->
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
        request: suspend () -> Response<Unit>,
    ): Result<Unit> = withContext(ioDispatcher) {
        executeChecked(request).map { }
    }

    override suspend fun executeRaw(
        request: suspend () -> Response<ResponseBody>,
    ): Result<Response<ResponseBody>> = withContext(ioDispatcher) {
        executeChecked(request)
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
