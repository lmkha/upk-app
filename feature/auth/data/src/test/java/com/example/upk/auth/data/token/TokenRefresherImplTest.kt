package com.example.upk.auth.data.token

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.data.remote.RefreshedTokens
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TokenRefresherImplTest {

    @Test
    fun `refresh delegates to auth remote data source and maps RefreshedTokens`() = runBlocking {
        val remoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.success(
                RefreshTokenDto(
                    accessToken = "new-access",
                    refreshToken = "new-refresh",
                ),
            ),
        )
        val refresher = TokenRefresherImpl(remoteDataSource)

        val result = refresher.refresh(refreshToken = "old-refresh")

        assertEquals(
            RefreshedTokens(accessToken = "new-access", refreshToken = "new-refresh"),
            result.getOrThrow(),
        )
        assertEquals(1, remoteDataSource.refreshTokenCallCount)
        assertEquals("old-refresh", remoteDataSource.lastRefreshToken)
    }

    @Test
    fun `refresh propagates failure from remote data source`() = runBlocking {
        val failure = ApiException(code = "UNAUTHENTICATED", message = "expired")
        val remoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.failure(failure),
        )
        val refresher = TokenRefresherImpl(remoteDataSource)

        val result = refresher.refresh(refreshToken = "old-refresh")

        assertSame(failure, result.exceptionOrNull())
        assertEquals(1, remoteDataSource.refreshTokenCallCount)
        assertEquals("old-refresh", remoteDataSource.lastRefreshToken)
    }
}
