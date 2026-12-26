package com.example.upk.auth.data.token

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TokenStoreImplTest {

    @Test
    fun `getAccessToken returns token from local data source`() {
        val localDataSource = FakeAuthLocalDataSource(accessToken = "access-123")
        val tokenStore = TokenStoreImpl(localDataSource)

        val token = tokenStore.getAccessToken()

        assertEquals("access-123", token)
        assertEquals(1, localDataSource.getAccessTokenCallCount)
    }

    @Test
    fun `getRefreshToken returns token from local data source`() {
        val localDataSource = FakeAuthLocalDataSource(refreshToken = "refresh-123")
        val tokenStore = TokenStoreImpl(localDataSource)

        val token = tokenStore.getRefreshToken()

        assertEquals("refresh-123", token)
        assertEquals(1, localDataSource.getRefreshTokenCallCount)
    }

    @Test
    fun `saveTokens delegates to local data source`() {
        val localDataSource = FakeAuthLocalDataSource()
        val tokenStore = TokenStoreImpl(localDataSource)

        tokenStore.saveTokens(accessToken = "new-access", refreshToken = "new-refresh")

        assertEquals(1, localDataSource.saveTokensCallCount)
        assertEquals("new-access", localDataSource.lastSavedAccessToken)
        assertEquals("new-refresh", localDataSource.lastSavedRefreshToken)
    }

    @Test
    fun `clearTokens delegates to local data source clearAll`() {
        val localDataSource = FakeAuthLocalDataSource(
            accessToken = "access-123",
            refreshToken = "refresh-123",
        )
        val tokenStore = TokenStoreImpl(localDataSource)

        tokenStore.clearTokens()

        assertEquals(1, localDataSource.clearAllCallCount)
        assertNull(tokenStore.getAccessToken())
        assertNull(tokenStore.getRefreshToken())
    }
}
