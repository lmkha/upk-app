package com.example.upk.auth.data.remote.rest

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    companion object {
        const val BASE_PATH = "dev/auth/api/Auth"
    }

    @POST("$BASE_PATH/refresh-token")
    suspend fun refreshToken(
        @Body requestBody: RefreshTokenRequest,
    ): Response<ApiResponseBody.Success<RefreshTokenDto>>
}
