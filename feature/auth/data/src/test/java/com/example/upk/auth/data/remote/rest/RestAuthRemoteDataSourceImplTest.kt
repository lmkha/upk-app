package com.example.upk.auth.data.remote.rest

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.ApiResponseBody
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import retrofit2.Response

class RestAuthRemoteDataSourceImplTest {

    @Test
    fun `refreshToken sends refresh token payload and returns unwrapped dto`() = runBlocking {
        val expectedDto = RefreshTokenDto(
            accessToken = "new-access",
            refreshToken = "new-refresh",
        )
        val fakeApi = FakeAuthApi(
            Response.success(
                ApiResponseBody.Success(data = expectedDto, message = "ok"),
            ),
        )
        val fakeRestApiClient = FakeRestApiClient()
        val dataSource = RestAuthRemoteDataSourceImpl(
            authApi = fakeApi,
            restApiClient = fakeRestApiClient,
        )

        val result = dataSource.refreshToken("old-refresh")

        assertEquals(expectedDto, result.getOrThrow())
        assertEquals(1, fakeRestApiClient.executeCallCount)
        assertEquals(1, fakeApi.refreshTokenCallCount)
        assertEquals(RefreshTokenRequest("old-refresh"), fakeApi.lastRequest)
    }

    @Test
    fun `refreshToken propagates failure from RestApiClient`() = runBlocking {
        val expectedError = ApiException(
            code = "UNAUTHENTICATED",
            message = "Refresh token expired",
        )
        val fakeApi = FakeAuthApi(
            Response.success(
                ApiResponseBody.Success(
                    data = RefreshTokenDto(
                        accessToken = "unused-access",
                        refreshToken = "unused-refresh",
                    ),
                ),
            ),
        )
        val fakeRestApiClient = FakeRestApiClient().apply {
            executeError = expectedError
        }
        val dataSource = RestAuthRemoteDataSourceImpl(
            authApi = fakeApi,
            restApiClient = fakeRestApiClient,
        )

        val result = dataSource.refreshToken("expired-refresh")

        assertSame(expectedError, result.exceptionOrNull())
        assertEquals(1, fakeRestApiClient.executeCallCount)
        assertEquals(1, fakeApi.refreshTokenCallCount)
        assertEquals(RefreshTokenRequest("expired-refresh"), fakeApi.lastRequest)
    }

    private class FakeAuthApi(
        private val response: Response<ApiResponseBody.Success<RefreshTokenDto>>,
    ) : AuthApi {

        var refreshTokenCallCount: Int = 0
            private set

        var lastRequest: RefreshTokenRequest? = null
            private set

        override suspend fun refreshToken(
            requestBody: RefreshTokenRequest,
        ): Response<ApiResponseBody.Success<RefreshTokenDto>> {
            refreshTokenCallCount++
            lastRequest = requestBody
            return response
        }
    }
}
