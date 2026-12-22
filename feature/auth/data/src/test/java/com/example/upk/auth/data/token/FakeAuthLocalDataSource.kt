package com.example.upk.auth.data.token

import com.example.upk.auth.data.local.datasource.AuthLocalDataSource

class FakeAuthLocalDataSource(
    private var accessToken: String? = null,
    private var refreshToken: String? = null,
) : AuthLocalDataSource {

    var getAccessTokenCallCount: Int = 0
        private set

    var getRefreshTokenCallCount: Int = 0
        private set

    var saveTokensCallCount: Int = 0
        private set

    var lastSavedAccessToken: String? = null
        private set

    var lastSavedRefreshToken: String? = null
        private set

    var clearAllCallCount: Int = 0
        private set

    override suspend fun getAccessToken(): String? {
        getAccessTokenCallCount++
        return accessToken
    }

    override suspend fun getRefreshToken(): String? {
        getRefreshTokenCallCount++
        return refreshToken
    }

    override suspend fun saveTokens(accessToken: String, refreshToken: String) {
        saveTokensCallCount++
        lastSavedAccessToken = accessToken
        lastSavedRefreshToken = refreshToken
        this.accessToken = accessToken
        this.refreshToken = refreshToken
    }

    override suspend fun clearAll() {
        clearAllCallCount++
        accessToken = null
        refreshToken = null
    }
}
