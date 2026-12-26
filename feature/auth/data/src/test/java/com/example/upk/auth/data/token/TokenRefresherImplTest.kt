package com.example.upk.auth.data.token

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.RefreshedTokens
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TokenRefresherImplTest {

    @Test
    fun `refresh routes REST transport to rest remote data source`() = runBlocking {
        val restRemoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.success(
                RefreshTokenDto(
                    accessToken = "rest-access",
                    refreshToken = "rest-refresh",
                ),
            ),
        )
        val grpcRemoteDataSource = FakeAuthRemoteDataSource()
        val refresher = TokenRefresherImpl(
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val result = refresher.refresh(
            refreshToken = "old-refresh",
            transport = AuthTransport.REST,
        )

        assertEquals(
            RefreshedTokens(accessToken = "rest-access", refreshToken = "rest-refresh"),
            result.getOrThrow(),
        )
        assertEquals(1, restRemoteDataSource.refreshTokenCallCount)
        assertEquals("old-refresh", restRemoteDataSource.lastRefreshToken)
        assertEquals(0, grpcRemoteDataSource.refreshTokenCallCount)
    }

    @Test
    fun `refresh routes GRPC transport to grpc remote data source`() = runBlocking {
        val restRemoteDataSource = FakeAuthRemoteDataSource()
        val grpcRemoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.success(
                RefreshTokenDto(
                    accessToken = "grpc-access",
                    refreshToken = "grpc-refresh",
                ),
            ),
        )
        val refresher = TokenRefresherImpl(
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val result = refresher.refresh(
            refreshToken = "old-refresh",
            transport = AuthTransport.GRPC,
        )

        assertEquals(
            RefreshedTokens(accessToken = "grpc-access", refreshToken = "grpc-refresh"),
            result.getOrThrow(),
        )
        assertEquals(0, restRemoteDataSource.refreshTokenCallCount)
        assertEquals(1, grpcRemoteDataSource.refreshTokenCallCount)
        assertEquals("old-refresh", grpcRemoteDataSource.lastRefreshToken)
    }

    @Test
    fun `refresh propagates failure from remote data source`() = runBlocking {
        val failure = ApiException(code = "UNAUTHENTICATED", message = "expired")
        val restRemoteDataSource = FakeAuthRemoteDataSource()
        val grpcRemoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.failure(failure),
        )
        val refresher = TokenRefresherImpl(
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val result = refresher.refresh(
            refreshToken = "old-refresh",
            transport = AuthTransport.GRPC,
        )

        assertSame(failure, result.exceptionOrNull())
        assertEquals(0, restRemoteDataSource.refreshTokenCallCount)
        assertEquals(1, grpcRemoteDataSource.refreshTokenCallCount)
    }
}
