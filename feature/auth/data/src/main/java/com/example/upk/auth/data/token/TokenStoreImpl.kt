package com.example.upk.auth.data.token

import com.example.upk.auth.data.local.datasource.AuthLocalDataSource
import com.example.upk.core.data.remote.TokenStore
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridges [TokenStore]'s synchronous persistence contract to [AuthLocalDataSource] (Proto
 * DataStore) without depending on any remote auth service.
 */
@Singleton
class TokenStoreImpl @Inject constructor(
    private val authLocalDataSource: AuthLocalDataSource,
) : TokenStore {

    override fun getAccessToken(): String? {
        return runBlocking { authLocalDataSource.getAccessToken() }
    }

    override fun getRefreshToken(): String? {
        return runBlocking { authLocalDataSource.getRefreshToken() }
    }

    override fun saveTokens(accessToken: String, refreshToken: String) {
        runBlocking { authLocalDataSource.saveTokens(accessToken, refreshToken) }
    }

    override fun clearTokens() {
        runBlocking { authLocalDataSource.clearAll() }
    }
}
