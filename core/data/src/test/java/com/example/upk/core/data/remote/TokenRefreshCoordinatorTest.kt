package com.example.upk.core.data.remote

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        val tokenProvider = FakeTokenProvider(token = "stored-token")
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.currentAccessToken()

        assertEquals("stored-token", result)
    }

    @Test
    fun `currentAccessToken returns null when no token is stored`() {
        val tokenProvider = FakeTokenProvider(token = null)
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.currentAccessToken()

        assertNull(result)
    }

    // ---------- Blocking refresh ----------

    @Test
    fun `refreshTokenBlocking refreshes token when stored token matches failed token`() {
        val tokenProvider = FakeTokenProvider(token = "old", refreshResult = "new")
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertEquals("new", result)
        assertEquals(1, tokenProvider.refreshCallCount)
        assertEquals(AuthTransport.REST, tokenProvider.lastRefreshTransport)
        assertEquals(0, tokenProvider.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking reuses already refreshed token without calling refresh again`() {
        val tokenProvider = FakeTokenProvider(token = "new", refreshResult = "newer")
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertEquals("new", result)
        assertEquals(0, tokenProvider.refreshCallCount)
        assertEquals(0, tokenProvider.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking refreshes when both failed token and stored token are null`() {
        val tokenProvider = FakeTokenProvider(token = null, refreshResult = "new")
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = null,
            transport = AuthTransport.REST,
        )

        assertEquals("new", result)
        assertEquals(1, tokenProvider.refreshCallCount)
        assertEquals(AuthTransport.REST, tokenProvider.lastRefreshTransport)
        assertEquals(0, tokenProvider.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking uses stored token when failed token is null`() {
        val tokenProvider = FakeTokenProvider(token = "stored", refreshResult = "new")
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = null,
            transport = AuthTransport.REST,
        )

        assertEquals("stored", result)
        assertEquals(0, tokenProvider.refreshCallCount)
        assertEquals(0, tokenProvider.clearCallCount)
    }

    @Test
    fun `refreshTokenBlocking clears tokens and returns null when refresh fails`() {
        val tokenProvider = FakeTokenProvider(token = "old", refreshResult = null)
        val coordinator = TokenRefreshCoordinator(tokenProvider, TrackingDispatcher())

        val result = coordinator.refreshTokenBlocking(
            failedAccessToken = "old",
            transport = AuthTransport.REST,
        )

        assertNull(result)
        assertEquals(1, tokenProvider.refreshCallCount)
        assertEquals(AuthTransport.REST, tokenProvider.lastRefreshTransport)
        assertEquals(1, tokenProvider.clearCallCount)
        assertNull(tokenProvider.token)
    }

    // ---------- Suspending refresh ----------

    @Test
    fun `refreshToken suspending overload refreshes token on injected dispatcher`() = runTest {
        val tokenProvider = FakeTokenProvider(token = "old", refreshResult = "new")
        val dispatcher = TrackingDispatcher()
        val coordinator = TokenRefreshCoordinator(tokenProvider, dispatcher)

        val result = coordinator.refreshToken(
            failedAccessToken = "old",
            transport = AuthTransport.GRPC,
        )

        assertEquals("new", result)
        assertEquals(1, dispatcher.dispatchCount)
        assertEquals(1, tokenProvider.refreshCallCount)
        assertEquals(AuthTransport.GRPC, tokenProvider.lastRefreshTransport)
        assertEquals(0, tokenProvider.clearCallCount)
    }

    // ---------- Concurrency ----------

    @Test
    fun `concurrent blocking and suspending refreshes share one lock and refresh only once`() = runTest {
        val executor = Executors.newFixedThreadPool(2)
        val dispatcher = executor.asCoroutineDispatcher()
        try {
            val bothStarted = CountDownLatch(2)
            val tokenProvider = SynchronizedRefreshTokenProvider(
                initialToken = "old",
                refreshResult = "new",
                onRefreshStarted = { Thread.sleep(50) },
            )
            val coordinator = TokenRefreshCoordinator(tokenProvider, dispatcher)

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
            assertEquals(1, tokenProvider.refreshCallCount)
            assertTrue(tokenProvider.clearCallCount == 0)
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

    private class SynchronizedRefreshTokenProvider(
        initialToken: String?,
        private val refreshResult: String?,
        private val onRefreshStarted: () -> Unit,
    ) : TokenProvider {
        @Volatile
        private var currentToken: String? = initialToken

        private val refreshCalls = AtomicInteger(0)
        private val clearCalls = AtomicInteger(0)

        val refreshCallCount: Int
            get() = refreshCalls.get()

        val clearCallCount: Int
            get() = clearCalls.get()

        override fun getAccessToken(): String? = currentToken

        override fun refreshToken(transport: AuthTransport): String? {
            refreshCalls.incrementAndGet()
            onRefreshStarted()
            currentToken = refreshResult
            return refreshResult
        }

        override fun clearTokens() {
            clearCalls.incrementAndGet()
            currentToken = null
        }
    }
}
