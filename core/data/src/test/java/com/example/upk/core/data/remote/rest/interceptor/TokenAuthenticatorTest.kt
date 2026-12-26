package com.example.upk.core.data.remote.rest.interceptor

import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.FakeTokenRefresher
import com.example.upk.core.data.remote.FakeTokenStore
import com.example.upk.core.data.remote.RefreshedTokens
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.rest.OkHttpTestSupport.fakeResponse
import com.example.upk.core.data.remote.rest.OkHttpTestSupport.request
import kotlinx.coroutines.Dispatchers
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * OkHttp calls Authenticator.authenticate() when the server answers 401.
 * Returning a Request makes OkHttp retry with it; returning null gives up.
 * The authenticator is exercised directly with hand-built 401 responses.
 */
class TokenAuthenticatorTest {

    private fun authenticator(
        tokenStore: FakeTokenStore,
        tokenRefresher: FakeTokenRefresher,
    ): TokenAuthenticator =
        TokenAuthenticator(
            TokenRefreshCoordinator(tokenStore, tokenRefresher, Dispatchers.Unconfined),
        )

    private fun unauthorized(token: String?, priorResponse: Response? = null): Response {
        val request = request {
            if (token != null) header("Authorization", "Bearer $token")
        }
        return fakeResponse(request, code = 401, priorResponse = priorResponse)
    }

    private fun successRefresh(accessToken: String = "new"): FakeTokenRefresher =
        FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = accessToken, refreshToken = "$accessToken-refresh"),
            ),
        )

    // ---------- Refresh path ----------

    @Test
    fun `refreshes token and retries with the new token when request used the current token`() {
        val tokenStore = FakeTokenStore(token = "old")
        val tokenRefresher = successRefresh("new")
        val authenticator = authenticator(tokenStore, tokenRefresher)

        val retry = authenticator.authenticate(null, unauthorized(token = "old"))

        assertNotNull(retry)
        assertEquals("Bearer new", retry!!.header("Authorization"))
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals(AuthTransport.REST, tokenRefresher.lastRefreshTransport)
        assertEquals(1, tokenStore.saveTokensCallCount)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `reuses a token already refreshed by another call without refreshing again`() {
        // Another request already refreshed: store holds "new" while this request still sent "old".
        val tokenStore = FakeTokenStore(token = "new")
        val tokenRefresher = successRefresh("newer")
        val authenticator = authenticator(tokenStore, tokenRefresher)

        val retry = authenticator.authenticate(null, unauthorized(token = "old"))

        assertEquals("Bearer new", retry!!.header("Authorization"))
        assertEquals(0, tokenRefresher.refreshCallCount)
    }

    @Test
    fun `refreshes when the request carried no Authorization header and no token is stored`() {
        val tokenStore = FakeTokenStore(token = null)
        val tokenRefresher = successRefresh("new")
        val authenticator = authenticator(tokenStore, tokenRefresher)

        val retry = authenticator.authenticate(null, unauthorized(token = null))

        assertEquals("Bearer new", retry!!.header("Authorization"))
        assertEquals(1, tokenRefresher.refreshCallCount)
    }

    @Test
    fun `uses stored token without refreshing when request had no Authorization header`() {
        // Documents current behavior: a stored token differs from the (absent) request token.
        val tokenStore = FakeTokenStore(token = "stored")
        val tokenRefresher = successRefresh("new")
        val authenticator = authenticator(tokenStore, tokenRefresher)

        val retry = authenticator.authenticate(null, unauthorized(token = null))

        assertEquals("Bearer stored", retry!!.header("Authorization"))
        assertEquals(0, tokenRefresher.refreshCallCount)
    }

    // ---------- Give-up paths ----------

    @Test
    fun `clears tokens and gives up when refresh fails`() {
        val tokenStore = FakeTokenStore(token = "old")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.failure(IllegalStateException("expired")),
        )
        val authenticator = authenticator(tokenStore, tokenRefresher)

        val retry = authenticator.authenticate(null, unauthorized(token = "old"))

        assertNull(retry)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals(1, tokenStore.clearCallCount)
        assertNull(tokenStore.token)
    }

    @Test
    fun `retries when there is one prior 401`() {
        val tokenStore = FakeTokenStore(token = "old")
        val tokenRefresher = successRefresh("new")
        val authenticator = authenticator(tokenStore, tokenRefresher)
        val first = unauthorized(token = "old")
        val second = unauthorized(token = "old", priorResponse = first)

        val retry = authenticator.authenticate(null, second)

        assertNotNull(retry)
    }

    @Test
    fun `gives up after two prior 401 responses to avoid an infinite loop`() {
        val tokenStore = FakeTokenStore(token = "old")
        val tokenRefresher = successRefresh("new")
        val authenticator = authenticator(tokenStore, tokenRefresher)
        val first = unauthorized(token = "old")
        val second = unauthorized(token = "old", priorResponse = first)
        val third = unauthorized(token = "old", priorResponse = second)

        val retry = authenticator.authenticate(null, third)

        assertNull(retry)
        assertEquals(0, tokenRefresher.refreshCallCount)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `retry request keeps url and other headers`() {
        val tokenStore = FakeTokenStore(token = "old")
        val tokenRefresher = successRefresh("new")
        val authenticator = authenticator(tokenStore, tokenRefresher)
        val original = request {
            header("Authorization", "Bearer old")
            header("X-Trace", "t1")
        }

        val retry = authenticator.authenticate(null, fakeResponse(original, code = 401))

        assertEquals(original.url, retry!!.url)
        assertEquals("t1", retry.header("X-Trace"))
        assertEquals(listOf("Bearer new"), retry.headers("Authorization"))
    }
}
