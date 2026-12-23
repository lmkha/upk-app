package com.example.upk.auth.data.remote.rest

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.CoreCommonModule
import com.example.upk.core.common.network.ApiException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import kotlin.coroutines.CoroutineContext

class RestAuthRemoteDataSourceImplTest {

    private val jsonType = "application/json".toMediaType()

    @Test
    fun `refreshToken sends refresh token payload and decodes success envelope`() = runBlocking {
        val fakeApi = FakeAuthApi(
            ok(
                """{"data":{"accessToken":"new-access","refreshToken":"new-refresh"},"message":"ok"}""",
            ),
        )
        val dataSource = RestAuthRemoteDataSourceImpl(
            authApi = fakeApi,
            json = CoreCommonModule.provideJson(),
            ioDispatcher = ImmediateDispatcher(),
        )

        val result = dataSource.refreshToken("old-refresh")

        assertEquals(
            RefreshTokenDto(
                accessToken = "new-access",
                refreshToken = "new-refresh",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, fakeApi.refreshTokenCallCount)
        assertEquals(RefreshTokenRequest("old-refresh"), fakeApi.lastRequest)
    }

    @Test
    fun `refreshToken maps HTTP error envelope to ApiException`() = runBlocking {
        val fakeApi = FakeAuthApi(
            Response.error(
                401,
                """{"message":"Refresh token expired","code":"UNAUTHENTICATED"}""".toResponseBody(jsonType),
            ),
        )
        val dataSource = RestAuthRemoteDataSourceImpl(
            authApi = fakeApi,
            json = CoreCommonModule.provideJson(),
            ioDispatcher = ImmediateDispatcher(),
        )

        val result = dataSource.refreshToken("expired-refresh")

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAUTHENTICATED", exception.code)
        assertEquals("Refresh token expired", exception.message)
        assertEquals(1, fakeApi.refreshTokenCallCount)
    }

    private fun ok(body: String): Response<ResponseBody> {
        val rawResponse = okhttp3.Response.Builder()
            .request(Request.Builder().url("http://localhost/test").build())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .build()
        return Response.success(body.toResponseBody(jsonType), rawResponse)
    }

    private class FakeAuthApi(
        private val response: Response<ResponseBody>,
    ) : AuthApi {

        var refreshTokenCallCount: Int = 0
            private set

        var lastRequest: RefreshTokenRequest? = null
            private set

        override suspend fun refreshToken(requestBody: RefreshTokenRequest): Response<ResponseBody> {
            refreshTokenCallCount++
            lastRequest = requestBody
            return response
        }
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }
}
