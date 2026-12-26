package com.example.upk.core.data.remote

/**
 * In-memory [TokenStore] for unit tests.
 *
 * The backing properties are named `token` and `storedRefreshToken` (not `accessToken` /
 * `refreshToken`) because Kotlin property getters would clash with the interface methods.
 */
class FakeTokenStore(
    var token: String? = null,
    var storedRefreshToken: String? = "refresh-token",
) : TokenStore {

    var saveTokensCallCount = 0
        private set
    var lastSavedAccessToken: String? = null
        private set
    var lastSavedRefreshToken: String? = null
        private set
    var clearCallCount = 0
        private set

    override fun getAccessToken(): String? = token

    override fun getRefreshToken(): String? = storedRefreshToken

    override fun saveTokens(accessToken: String, refreshToken: String) {
        saveTokensCallCount++
        lastSavedAccessToken = accessToken
        lastSavedRefreshToken = refreshToken
        token = accessToken
        storedRefreshToken = refreshToken
    }

    override fun clearTokens() {
        clearCallCount++
        token = null
        storedRefreshToken = null
    }
}
