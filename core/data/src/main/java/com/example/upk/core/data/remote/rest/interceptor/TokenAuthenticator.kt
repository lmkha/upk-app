package com.example.upk.core.data.remote.rest.interceptor

import com.example.upk.core.data.remote.RestTokenRefresher
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.TokenRefresher
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenAuthenticator @Inject constructor(
    private val tokenRefreshCoordinator: TokenRefreshCoordinator,
    @RestTokenRefresher private val tokenRefresher: TokenRefresher,
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        // Prevent infinite retry loops if the server consistently returns a 401 error
        if (generateSequence(response) { it.priorResponse }.count() > 2) {
            return null
        }

        val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")
        val newToken = tokenRefreshCoordinator.refreshTokenBlocking(
            failedAccessToken = requestToken,
            refresher = tokenRefresher,
        ) ?: return null

        return response.request.newBuilder()
            .header("Authorization", "Bearer $newToken")
            .build()
    }
}
