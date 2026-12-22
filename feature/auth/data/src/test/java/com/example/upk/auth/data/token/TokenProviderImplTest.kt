package com.example.upk.auth.data.token

import com.example.upk.auth.data.AuthPreferences
import com.example.upk.auth.data.FakeDataStore
import com.example.upk.auth.data.authPreferences
import com.example.upk.auth.data.authSession
import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.data.remote.AuthTransport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TokenProviderImplTest {

    // ---------- Read token ----------

    @Test
    fun `getAccessToken returns token from local data source`() {
        val dataStore = FakeDataStore(AuthPreferences.getDefaultInstance())
        val localDataSource = FakeAuthLocalDataSource(accessToken = "access-123")
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = FakeAuthRemoteDataSource(),
            grpcAuthRemoteDataSource = FakeAuthRemoteDataSource(),
        )

        val token = tokenProvider.getAccessToken()

        assertEquals("access-123", token)
        assertEquals(1, localDataSource.getAccessTokenCallCount)
    }

    // ---------- Refresh token ----------

    @Test
    fun `refreshToken returns null without calling any remote when local refresh token is missing`() {
        val dataStore = FakeDataStore(AuthPreferences.getDefaultInstance())
        val localDataSource = FakeAuthLocalDataSource(refreshToken = null)
        val restRemoteDataSource = FakeAuthRemoteDataSource()
        val grpcRemoteDataSource = FakeAuthRemoteDataSource()
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val newToken = tokenProvider.refreshToken(AuthTransport.REST)

        assertNull(newToken)
        assertEquals(0, restRemoteDataSource.refreshTokenCallCount)
        assertEquals(0, grpcRemoteDataSource.refreshTokenCallCount)
        assertEquals(0, localDataSource.saveTokensCallCount)
    }

    @Test
    fun `refreshToken returns null without calling any remote when local refresh token is empty`() {
        val dataStore = FakeDataStore(AuthPreferences.getDefaultInstance())
        val localDataSource = FakeAuthLocalDataSource(refreshToken = "")
        val restRemoteDataSource = FakeAuthRemoteDataSource()
        val grpcRemoteDataSource = FakeAuthRemoteDataSource()
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val newToken = tokenProvider.refreshToken(AuthTransport.GRPC)

        assertNull(newToken)
        assertEquals(0, restRemoteDataSource.refreshTokenCallCount)
        assertEquals(0, grpcRemoteDataSource.refreshTokenCallCount)
        assertEquals(0, localDataSource.saveTokensCallCount)
    }

    @Test
    fun `refreshToken routes REST transport to rest remote data source`() {
        val dataStore = FakeDataStore(AuthPreferences.getDefaultInstance())
        val localDataSource = FakeAuthLocalDataSource(
            accessToken = "old-access",
            refreshToken = "old-refresh",
        )
        val restRemoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.success(
                RefreshTokenDto(
                    accessToken = "rest-access",
                    refreshToken = "rest-refresh",
                ),
            ),
        )
        val grpcRemoteDataSource = FakeAuthRemoteDataSource()
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val newToken = tokenProvider.refreshToken(AuthTransport.REST)

        assertEquals("rest-access", newToken)
        assertEquals(1, restRemoteDataSource.refreshTokenCallCount)
        assertEquals("old-refresh", restRemoteDataSource.lastRefreshToken)
        assertEquals(0, grpcRemoteDataSource.refreshTokenCallCount)
        assertEquals(1, localDataSource.saveTokensCallCount)
        assertEquals("rest-access", localDataSource.lastSavedAccessToken)
        assertEquals("rest-refresh", localDataSource.lastSavedRefreshToken)
    }

    @Test
    fun `refreshToken routes GRPC transport to grpc remote data source`() {
        val dataStore = FakeDataStore(AuthPreferences.getDefaultInstance())
        val localDataSource = FakeAuthLocalDataSource(
            accessToken = "old-access",
            refreshToken = "old-refresh",
        )
        val restRemoteDataSource = FakeAuthRemoteDataSource()
        val grpcRemoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.success(
                RefreshTokenDto(
                    accessToken = "grpc-access",
                    refreshToken = "grpc-refresh",
                ),
            ),
        )
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val newToken = tokenProvider.refreshToken(AuthTransport.GRPC)

        assertEquals("grpc-access", newToken)
        assertEquals(0, restRemoteDataSource.refreshTokenCallCount)
        assertEquals(1, grpcRemoteDataSource.refreshTokenCallCount)
        assertEquals("old-refresh", grpcRemoteDataSource.lastRefreshToken)
        assertEquals(1, localDataSource.saveTokensCallCount)
        assertEquals("grpc-access", localDataSource.lastSavedAccessToken)
        assertEquals("grpc-refresh", localDataSource.lastSavedRefreshToken)
    }

    @Test
    fun `refreshToken returns null and preserves local tokens when remote fails`() {
        val dataStore = FakeDataStore(AuthPreferences.getDefaultInstance())
        val localDataSource = FakeAuthLocalDataSource(
            accessToken = "old-access",
            refreshToken = "old-refresh",
        )
        val restRemoteDataSource = FakeAuthRemoteDataSource()
        val grpcRemoteDataSource = FakeAuthRemoteDataSource(
            refreshResult = Result.failure(ApiException(code = "UNAUTHENTICATED", message = "expired")),
        )
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = restRemoteDataSource,
            grpcAuthRemoteDataSource = grpcRemoteDataSource,
        )

        val newToken = tokenProvider.refreshToken(AuthTransport.GRPC)

        assertNull(newToken)
        assertEquals(0, restRemoteDataSource.refreshTokenCallCount)
        assertEquals(1, grpcRemoteDataSource.refreshTokenCallCount)
        assertEquals(0, localDataSource.saveTokensCallCount)
        assertEquals("old-access", tokenProvider.getAccessToken())
    }

    // ---------- Clear tokens ----------

    @Test
    fun `clearTokens resets auth preferences data store to default instance`() = runBlocking {
        val initialPrefs = authPreferences {
            activeUserId = "user-1"
            sessions.put(
                "user-1",
                authSession {
                    userId = "user-1"
                    accessToken = "access-123"
                    refreshToken = "refresh-123"
                },
            )
        }
        val dataStore = FakeDataStore(initialPrefs)
        val localDataSource = FakeAuthLocalDataSource()
        val tokenProvider = TokenProviderImpl(
            authDataStore = dataStore,
            authLocalDataSource = localDataSource,
            restAuthRemoteDataSource = FakeAuthRemoteDataSource(),
            grpcAuthRemoteDataSource = FakeAuthRemoteDataSource(),
        )

        tokenProvider.clearTokens()

        assertEquals(AuthPreferences.getDefaultInstance(), dataStore.data.first())
    }
}
