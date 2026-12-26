package com.example.upk.core.data.remote

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

class TokenRefreshCoordinatorTest {

    // ---------- Current access token ----------

    @Test
    fun `currentAccessToken returns stored access token`() {
        val tokenStore = FakeTokenStore(token = "stored-token")
        val coordinator = TokenRefreshCoordinator(tokenStore, FakeTokenRefresher(), TrackingDispatcher())

        val result = coordinator.currentAccessToken()

        assertEquals("stored-token", result)
    }

    @Test
    fun `currentAccessToken returns null when no token is stored`() {
        val tokenStore = FakeTokenStore(token = null)
        val coordinator = TokenRefreshCoordinator(tokenStore, FakeTokenRefresher(), TrackingDispatcher())

        val result = coordinator.currentAccessToken()

        assertNull(result)
    }

    // ---------- Blocking refresh ----------

    @Test
    fun `refreshTokenBlocking refreshes and saves tokens when stored token matches failed token`() {
        val tokenStore = FakeTokenStore(token = "old", storedRefreshToken = "old-refresh")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "new", refreshToken = "new-refresh")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertEquals("new", result)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals("old-refresh", tokenRefresher.lastRefreshToken)
        assertEquals(AuthTransport.REST, tokenRefresher.lastRefreshTransport)
        assertEquals(1, tokenStore.saveTokensCallCount)
        assertEquals("new", tokenStore.token)
        assertEquals("new-refresh", tokenStore.storedRefreshToken)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking reuses already refreshed token without calling refresh again`() {
        val tokenStore = FakeTokenStore(token = "new")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "newer", refreshToken = "newer-refresh")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertEquals("new", result)
        assertEquals(0, tokenRefresher.refreshCallCount)
        assertEquals(0, tokenStore.saveTokensCallCount)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking refreshes when both failed token and stored token are null`() {
        val tokenStore = FakeTokenStore(token = null, storedRefreshToken = "old-refresh")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "new", refreshToken = "new-refresh")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = null,
            transport = AuthTransport.REST,
        )

        assertEquals("new", result)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals("old-refresh", tokenRefresher.lastRefreshToken)
        assertEquals(AuthTransport.REST, tokenRefresher.lastRefreshTransport)
        assertEquals(1, tokenStore.saveTokensCallCount)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking uses stored token when failed token is null`() {
        val tokenStore = FakeTokenStore(token = "stored")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "new", refreshToken = "new-refresh")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = null,
            transport = AuthTransport.REST,
        )

        assertEquals("stored", result)
        assertEquals(0, tokenRefresher.refreshCallCount)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking clears tokens without calling refresher when refresh token is null`() {
        val tokenStore = FakeTokenStore(token = "old", storedRefreshToken = null)
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "new", refreshToken = "new-refresh")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertNull(result)
        assertEquals(0, tokenRefresher.refreshCallCount)
        assertEquals(0, tokenStore.saveTokensCallCount)
        assertEquals(1, tokenStore.clearCallCount)
        assertNull(tokenStore.token)
        assertNull(tokenStore.storedRefreshToken)
    }

    @Test
    fun `refreshTokenBlocking clears tokens without calling refresher when refresh token is empty`() {
        val tokenStore = FakeTokenStore(token = "old", storedRefreshToken = "")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "new", refreshToken = "new-refresh")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.GRPC,
        )

        assertNull(result)
        assertEquals(0, tokenRefresher.refreshCallCount)
        assertEquals(0, tokenStore.saveTokensCallCount)
        assertEquals(1, tokenStore.clearCallCount)
        assertNull(tokenStore.token)
        assertNull(tokenStore.storedRefreshToken)
    }

    @Test
    fun `refreshTokenBlocking clears tokens and returns null when refresh fails`() {
        val tokenStore = FakeTokenStore(token = "old", storedRefreshToken = "old-refresh")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.failure(IllegalStateException("expired")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertNull(result)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals("old-refresh", tokenRefresher.lastRefreshToken)
        assertEquals(AuthTransport.REST, tokenRefresher.lastRefreshTransport)
        assertEquals(0, tokenStore.saveTokensCallCount)
        assertEquals(1, tokenStore.clearCallCount)
        assertNull(tokenStore.token)
        assertNull(tokenStore.storedRefreshToken)
    }

    // ---------- Suspending refresh ----------

    @Test
    fun `refreshToken suspending overload refreshes token on injected dispatcher`() = runTest {
        val tokenStore = FakeTokenStore(token = "old", storedRefreshToken = "old-refresh")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(RefreshedTokens(accessToken = "new", refreshToken = "new-refresh")),
        )
        val dispatcher = TrackingDispatcher()
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, dispatcher)

        val result = coordinator.refreshToken(
            failedAccessToken = "old",
            transport = AuthTransport.GRPC,
        )

        assertEquals("new", result)
        assertEquals(1, dispatcher.dispatchCount)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals("old-refresh", tokenRefresher.lastRefreshToken)
        assertEquals(AuthTransport.GRPC, tokenRefresher.lastRefreshTransport)
        assertEquals(1, tokenStore.saveTokensCallCount)
        assertEquals("new", tokenStore.token)
        assertEquals("new-refresh", tokenStore.storedRefreshToken)
        assertEquals(0, tokenStore.clearCallCount)
    }

    // ---------- Concurrency ----------

    @Test
    fun `concurrent blocking and suspending refreshes share one lock and refresh only once`() = runTest {
        val executor = Executors.newFixedThreadPool(2)
        val dispatcher = executor.asCoroutineDispatcher()
        try {
            val bothStarted = CountDownLatch(2)
            val tokenStore = SynchronizedTokenStore(
                initialAccessToken = "old",
                initialRefreshToken = "old-refresh",
            )
            val tokenRefresher = SynchronizedTokenRefresher(
                refreshResult = Result.success(
                    RefreshedTokens(accessToken = "new", refreshToken = "new-refresh"),
                ),
                onRefreshStarted = { Thread.sleep(50) },
            )
            val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, dispatcher)

            val blockingFuture = executor.submit<String?> {
                bothStarted.countDown()
                bothStarted.await(5, TimeUnit.SECONDS)
                coordinator.refreshTokenBlocking(
                    failedAccessToken = "old",
                    transport = AuthTransport.REST,
                )
            }
            val suspendingDeferred = async(dispatcher) {
                bothStarted.countDown()
                bothStarted.await(5, TimeUnit.SECONDS)
                coordinator.refreshToken(
                    failedAccessToken = "old",
                    transport = AuthTransport.GRPC,
                )
            }

            val blockingResult = blockingFuture.get(5, TimeUnit.SECONDS)
            val suspendingResult = suspendingDeferred.await()

            assertEquals("new", blockingResult)
            assertEquals("new", suspendingResult)
            assertEquals(1, tokenRefresher.refreshCallCount)
            assertEquals(1, tokenStore.saveTokensCallCount)
            assertEquals(0, tokenStore.clearCallCount)
        } finally {
            executor.shutdownNow()
        }
    }

    private class TrackingDispatcher : CoroutineDispatcher() {
        var dispatchCount = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount++
            block.run()
        }
    }

    private class SynchronizedTokenStore(
        initialAccessToken: String?,
        initialRefreshToken: String?,
    ) : TokenStore {
        @Volatile
        private var currentAccessToken: String? = initialAccessToken

        @Volatile
        private var currentRefreshToken: String? = initialRefreshToken

        private val saveCalls = AtomicInteger(0)
        private val clearCalls = AtomicInteger(0)

        val saveTokensCallCount: Int
            get() = saveCalls.get()

        val clearCallCount: Int
            get() = clearCalls.get()

        override fun getAccessToken(): String? = currentAccessToken

        override fun getRefreshToken(): String? = currentRefreshToken

        override fun saveTokens(accessToken: String, refreshToken: String) {
            saveCalls.incrementAndGet()
            currentAccessToken = accessToken
            currentRefreshToken = refreshToken
        }

        override fun clearTokens() {
            clearCalls.incrementAndGet()
            currentAccessToken = null
            currentRefreshToken = null
        }
    }

    private class SynchronizedTokenRefresher(
        private val refreshResult: Result<RefreshedTokens>,
        private val onRefreshStarted: () -> Unit,
    ) : TokenRefresher {
        private val refreshCalls = AtomicInteger(0)

        val refreshCallCount: Int
            get() = refreshCalls.get()

        override suspend fun refresh(
            refreshToken: String,
            transport: AuthTransport,
        ): Result<RefreshedTokens> {
            refreshCalls.incrementAndGet()
            onRefreshStarted()
            return refreshResult
        }
    }
}
