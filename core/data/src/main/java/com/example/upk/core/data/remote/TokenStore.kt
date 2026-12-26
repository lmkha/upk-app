package com.example.upk.core.data.remote

/**
 * Synchronous contract for local access/refresh token persistence.
 *
 * Implementations only read, write, and clear locally stored tokens (no remote calls or transport
 * routing) so request interceptors remain decoupled from network auth services.
 */
interface TokenStore {
    fun getAccessToken(): String?
    fun getRefreshToken(): String?
    fun saveTokens(accessToken: String, refreshToken: String)
    fun clearTokens()
}
