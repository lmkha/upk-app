package com.example.upk.auth.data.remote.grpc

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.grpcproto.auth.v1.AuthServiceGrpcKt
import com.example.upk.core.grpcproto.auth.v1.RefreshTokenRequest
import com.example.upk.core.grpcproto.auth.v1.RefreshTokenResponse
import com.example.upk.core.grpcproto.auth.v1.refreshTokenResponse
import io.grpc.inprocess.InProcessChannelBuilder
import io.grpc.inprocess.InProcessServerBuilder
import io.grpc.testing.GrpcCleanupRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GrpcAuthRemoteDataSourceImplTest {

    @get:Rule
    val grpcCleanup: GrpcCleanupRule = GrpcCleanupRule()

    @Test
    fun `refreshToken sends refresh token request and maps response to dto`() = runBlocking {
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "new-access"
                refreshToken = "new-refresh"
            }
        }
        val fakeGrpcApiClient = FakeGrpcApiClient()
        val dataSource = createDataSource(service, fakeGrpcApiClient)

        val result = dataSource.refreshToken("old-refresh")

        assertEquals(
            RefreshTokenDto(
                accessToken = "new-access",
                refreshToken = "new-refresh",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, fakeGrpcApiClient.executeCallCount)
        assertEquals(1, service.callCount)
        assertEquals("old-refresh", service.lastRequest?.refreshToken)
    }

    @Test
    fun `refreshToken fails when response has blank access token`() = runBlocking {
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "   "
                refreshToken = "new-refresh"
            }
        }
        val fakeGrpcApiClient = FakeGrpcApiClient()
        val dataSource = createDataSource(service, fakeGrpcApiClient)

        val result = dataSource.refreshToken("old-refresh")

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, fakeGrpcApiClient.executeCallCount)
        assertEquals(1, service.callCount)
    }

    @Test
    fun `refreshToken fails when response has blank refresh token`() = runBlocking {
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "new-access"
                refreshToken = ""
            }
        }
        val fakeGrpcApiClient = FakeGrpcApiClient()
        val dataSource = createDataSource(service, fakeGrpcApiClient)

        val result = dataSource.refreshToken("old-refresh")

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, fakeGrpcApiClient.executeCallCount)
        assertEquals(1, service.callCount)
    }

    @Test
    fun `refreshToken propagates failure from GrpcApiClient`() = runBlocking {
        val expectedError = ApiException(
            code = "UNAUTHENTICATED",
            message = "Refresh token expired",
        )
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "unused-access"
                refreshToken = "unused-refresh"
            }
        }
        val fakeGrpcApiClient = FakeGrpcApiClient().apply {
            executeError = expectedError
        }
        val dataSource = createDataSource(service, fakeGrpcApiClient)

        val result = dataSource.refreshToken("expired-refresh")

        assertSame(expectedError, result.exceptionOrNull())
        assertEquals(1, fakeGrpcApiClient.executeCallCount)
        assertEquals(1, service.callCount)
        assertEquals("expired-refresh", service.lastRequest?.refreshToken)
    }

    private fun createDataSource(
        service: FakeAuthService,
        grpcApiClient: FakeGrpcApiClient,
    ): GrpcAuthRemoteDataSourceImpl {
        val serverName = InProcessServerBuilder.generateName()
        val server = grpcCleanup.register(
            InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(service)
                .build()
                .start(),
        )
        val channel = grpcCleanup.register(
            InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .build(),
        )
        checkNotNull(server)
        val stub = AuthServiceGrpcKt.AuthServiceCoroutineStub(channel)
        return GrpcAuthRemoteDataSourceImpl(stub, grpcApiClient)
    }

    private class FakeAuthService(
        private val handler: suspend (RefreshTokenRequest) -> RefreshTokenResponse,
    ) : AuthServiceGrpcKt.AuthServiceCoroutineImplBase() {

        var callCount: Int = 0
            private set

        var lastRequest: RefreshTokenRequest? = null
            private set

        override suspend fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse {
            callCount++
            lastRequest = request
            return handler(request)
        }
    }
}
