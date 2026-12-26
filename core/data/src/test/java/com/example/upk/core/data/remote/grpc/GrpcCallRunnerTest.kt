package com.example.upk.core.data.remote.grpc

import com.example.upk.core.common.network.ApiException
import com.example.upk.core.data.remote.FakeTokenRefresher
import com.example.upk.core.data.remote.FakeTokenStore
import com.example.upk.core.data.remote.RefreshedTokens
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.TokenRefresher
import com.example.upk.core.data.remote.TokenStore
import com.google.protobuf.Any as ProtoAny
import com.google.rpc.ErrorInfo
import com.google.rpc.Status as RpcStatus
import io.grpc.Metadata
import io.grpc.Status as GrpcStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

class GrpcCallRunnerTest {

    // ---------- Unary success and errors ----------

    @Test
    fun `execute returns success value`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())

        val result = runner.execute { "ok" }

        assertEquals("ok", result.getOrThrow())
    }

    @Test
    fun `execute maps StatusException rich error trailer into ApiException`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())
        val info = ErrorInfo.newBuilder().setReason("ORDER_NOT_FOUND").build()
        val rpcStatus = RpcStatus.newBuilder()
            .setCode(GrpcStatus.Code.NOT_FOUND.value())
            .setMessage("Order missing")
            .addDetails(
                ProtoAny.newBuilder()
                    .setTypeUrl("type.googleapis.com/google.rpc.ErrorInfo")
                    .setValue(info.toByteString())
                    .build(),
            )
            .build()
        val trailers = Metadata().apply {
            put(GrpcErrorMapper.STATUS_DETAILS_KEY, rpcStatus.toByteArray())
        }

        val result = runner.execute<String> {
            throw GrpcStatus.NOT_FOUND.asException(trailers)
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("ORDER_NOT_FOUND", exception.code)
        assertEquals("Order missing", exception.message)
    }

    @Test
    fun `execute maps StatusRuntimeException fallback into ApiException`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())

        val result = runner.execute<String> {
            throw GrpcStatus.UNAVAILABLE.withDescription("Service down").asRuntimeException()
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAVAILABLE", exception.code)
        assertEquals("Service down", exception.message)
    }

    @Test
    fun `execute preserves non gRPC exception in failure`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())
        val io = IOException("socket closed")

        val result = runner.execute<String> { throw io }

        assertSame(io, result.exceptionOrNull())
    }

    @Test
    fun `execute rethrows CancellationException when coroutine is cancelled`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())
        val deferred = async {
            runner.execute<String> {
                this@async.cancel()
                throw CancellationException("cancelled")
            }
        }

        try {
            deferred.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // execute must not swallow cancellation into a Result.failure
        }
    }

    @Test
    fun `execute returns failure for spurious CancellationException when coroutine is active`() =
        runBlocking {
            val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())

            val result = runner.execute<String> { throw CancellationException("spurious") }

            assertTrue(result.exceptionOrNull() is CancellationException)
        }

    // ---------- Unary UNAUTHENTICATED refresh and retry ----------

    @Test
    fun `execute refreshes token once and retries on UNAUTHENTICATED`() = runTest {
        val tokenStore = FakeTokenStore(token = "expired")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
            ),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = coordinator,
            tokenRefresher = tokenRefresher,
        )
        var attempts = 0

        val result = runner.execute {
            attempts++
            if (attempts == 1) {
                throw GrpcStatus.UNAUTHENTICATED.withDescription("expired").asException()
            }
            "retried-ok"
        }

        assertEquals("retried-ok", result.getOrThrow())
        assertEquals(2, attempts)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals(0, tokenStore.clearCallCount)
    }

    @Test
    fun `execute retries at most once when UNAUTHENTICATED repeats`() = runTest {
        val tokenStore = FakeTokenStore(token = "expired")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = "still-bad", refreshToken = "still-bad-refresh"),
            ),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = coordinator,
            tokenRefresher = tokenRefresher,
        )
        var attempts = 0

        val result = runner.execute<String> {
            attempts++
            val message = if (attempts == 1) "first failure" else "second failure"
            throw GrpcStatus.UNAUTHENTICATED.withDescription(message).asException()
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAUTHENTICATED", exception.code)
        assertEquals("second failure", exception.message)
        assertEquals(2, attempts)
        assertEquals(1, tokenRefresher.refreshCallCount)
    }

    @Test
    fun `execute does not retry and clears tokens when refresh fails`() = runTest {
        val tokenStore = FakeTokenStore(token = "expired")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.failure(IllegalStateException("expired")),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = coordinator,
            tokenRefresher = tokenRefresher,
        )
        var attempts = 0

        val result = runner.execute<String> {
            attempts++
            throw GrpcStatus.UNAUTHENTICATED.withDescription("expired").asException()
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAUTHENTICATED", exception.code)
        assertEquals(1, attempts)
        assertEquals(1, tokenRefresher.refreshCallCount)
        assertEquals(1, tokenStore.clearCallCount)
    }

    @Test
    fun `execute does not retry when tokenRefreshCoordinator is null`() = runTest {
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = null,
        )
        var attempts = 0

        val result = runner.execute<String> {
            attempts++
            throw GrpcStatus.UNAUTHENTICATED.withDescription("expired").asException()
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAUTHENTICATED", exception.code)
        assertEquals(1, attempts)
    }

    @Test
    fun `execute does not refresh on non UNAUTHENTICATED gRPC error`() = runTest {
        val tokenStore = FakeTokenStore(token = "valid")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
            ),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = coordinator,
            tokenRefresher = tokenRefresher,
        )
        var attempts = 0

        val result = runner.execute<String> {
            attempts++
            throw GrpcStatus.PERMISSION_DENIED.withDescription("forbidden").asException()
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("PERMISSION_DENIED", exception.code)
        assertEquals(1, attempts)
        assertEquals(0, tokenRefresher.refreshCallCount)
    }

    @Test
    fun `concurrent UNAUTHENTICATED calls share one refresh and both succeed`() = runTest {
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
            val coordinator = TokenRefreshCoordinator(tokenStore, dispatcher)
            val runner = GrpcCallRunner(
                ioDispatcher = ImmediateDispatcher(),
                tokenRefreshCoordinator = coordinator,
                tokenRefresher = tokenRefresher,
            )

            val first = async(dispatcher) {
                bothStarted.countDown()
                bothStarted.await(5, TimeUnit.SECONDS)
                var attempts = 0
                runner.execute {
                    attempts++
                    if (attempts == 1) throw GrpcStatus.UNAUTHENTICATED.asException()
                    "first-ok"
                }
            }
            val second = async(dispatcher) {
                bothStarted.countDown()
                bothStarted.await(5, TimeUnit.SECONDS)
                var attempts = 0
                runner.execute {
                    attempts++
                    if (attempts == 1) throw GrpcStatus.UNAUTHENTICATED.asException()
                    "second-ok"
                }
            }

            assertEquals("first-ok", first.await().getOrThrow())
            assertEquals("second-ok", second.await().getOrThrow())
            assertEquals(1, tokenRefresher.refreshCallCount)
        } finally {
            executor.shutdownNow()
        }
    }

    // ---------- Streaming ----------

    @Test
    fun `executeStream emits all items on success`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())

        val items = runner.executeStream {
            flow {
                emit(1)
                emit(2)
                emit(3)
            }
        }.toList()

        assertEquals(listOf(1, 2, 3), items)
    }

    @Test
    fun `executeStream maps StatusException to ApiException`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())

        try {
            runner.executeStream<Int> {
                flow { throw GrpcStatus.INTERNAL.withDescription("boom").asException() }
            }.toList()
            fail("expected ApiException")
        } catch (expected: ApiException) {
            assertEquals("INTERNAL", expected.code)
            assertEquals("boom", expected.message)
        }
    }

    @Test
    fun `executeStream preserves non gRPC exception`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())
        val io = IOException("stream closed")

        try {
            runner.executeStream<Int> {
                flow { throw io }
            }.toList()
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("stream closed", expected.message)
        }
    }

    @Test
    fun `executeStream refreshes and retries once on UNAUTHENTICATED before first emission`() =
        runTest {
            val tokenStore = FakeTokenStore(token = "expired")
            val tokenRefresher = FakeTokenRefresher(
                refreshResult = Result.success(
                    RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
                ),
            )
            val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
            val runner = GrpcCallRunner(
                ioDispatcher = ImmediateDispatcher(),
                tokenRefreshCoordinator = coordinator,
                tokenRefresher = tokenRefresher,
            )
            var attempts = 0

            val items = runner.executeStream {
                attempts++
                flow {
                    if (attempts == 1) {
                        throw GrpcStatus.UNAUTHENTICATED.withDescription("expired").asException()
                    }
                    emit("a")
                    emit("b")
                }
            }.toList()

            assertEquals(listOf("a", "b"), items)
            assertEquals(2, attempts)
            assertEquals(1, tokenRefresher.refreshCallCount)
        }

    @Test
    fun `executeStream maps gRPC failure when retry after UNAUTHENTICATED fails`() = runTest {
        val tokenStore = FakeTokenStore(token = "expired")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = "still-bad", refreshToken = "still-bad-refresh"),
            ),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = coordinator,
            tokenRefresher = tokenRefresher,
        )
        var attempts = 0

        try {
            runner.executeStream<String> {
                attempts++
                flow {
                    val message = if (attempts == 1) "first failure" else "second failure"
                    throw GrpcStatus.UNAUTHENTICATED.withDescription(message).asException()
                }
            }.toList()
            fail("expected ApiException")
        } catch (expected: ApiException) {
            assertEquals("UNAUTHENTICATED", expected.code)
            assertEquals("second failure", expected.message)
        }

        assertEquals(2, attempts)
        assertEquals(1, tokenRefresher.refreshCallCount)
    }

    @Test
    fun `executeStream does not retry on UNAUTHENTICATED after emitting an item`() = runTest {
        val tokenStore = FakeTokenStore(token = "expired")
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
            ),
        )
        val coordinator = TokenRefreshCoordinator(tokenStore, ImmediateDispatcher())
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = coordinator,
            tokenRefresher = tokenRefresher,
        )
        val emitted = mutableListOf<String>()
        var attempts = 0

        try {
            runner.executeStream {
                attempts++
                flow {
                    emit("first")
                    throw GrpcStatus.UNAUTHENTICATED.withDescription("mid-stream").asException()
                }
            }.collect { emitted += it }
            fail("expected ApiException")
        } catch (expected: ApiException) {
            assertEquals("UNAUTHENTICATED", expected.code)
            assertEquals("mid-stream", expected.message)
        }

        assertEquals(listOf("first"), emitted)
        assertEquals(1, attempts)
        assertEquals(0, tokenRefresher.refreshCallCount)
    }

    @Test
    fun `executeStream does not retry when tokenRefreshCoordinator is null`() = runTest {
        val runner = GrpcCallRunner(
            ioDispatcher = ImmediateDispatcher(),
            tokenRefreshCoordinator = null,
        )
        var attempts = 0

        try {
            runner.executeStream<String> {
                attempts++
                flow { throw GrpcStatus.UNAUTHENTICATED.asException() }
            }.toList()
            fail("expected ApiException")
        } catch (expected: ApiException) {
            assertEquals("UNAUTHENTICATED", expected.code)
        }

        assertEquals(1, attempts)
    }

    @Test
    fun `executeStream rethrows CancellationException when coroutine is cancelled`() = runBlocking {
        val runner = GrpcCallRunner(ioDispatcher = ImmediateDispatcher())
        val deferred = async {
            runner.executeStream<String> {
                flow {
                    this@async.cancel()
                    throw CancellationException("cancelled stream")
                }
            }.toList()
        }

        try {
            deferred.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // executeStream must not swallow cancellation
        }
    }

    // ---------- Thread offloading ----------

    @Test
    fun `execute runs token lookup and request on ioDispatcher`() = runBlocking {
        val ioThread = AtomicReference<Thread>()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "grpc-io-test").also(ioThread::set)
        }
        val ioDispatcher = executor.asCoroutineDispatcher()
        try {
            val callerThread = Thread.currentThread()
            var tokenLookupThread: Thread? = null
            var requestThread: Thread? = null
            val tokenStore = object : TokenStore {
                override fun getAccessToken(): String? {
                    tokenLookupThread = Thread.currentThread()
                    return "token"
                }

                override fun getRefreshToken(): String? = null

                override fun saveTokens(accessToken: String, refreshToken: String) = Unit

                override fun clearTokens() = Unit
            }
            val coordinator = TokenRefreshCoordinator(tokenStore, ioDispatcher)
            val runner = GrpcCallRunner(
                ioDispatcher = ioDispatcher,
                tokenRefreshCoordinator = coordinator,
                tokenRefresher = FakeTokenRefresher(),
            )

            val result = runner.execute {
                requestThread = Thread.currentThread()
                "ok"
            }

            assertEquals("ok", result.getOrThrow())
            assertNotNull(ioThread.get())
            assertSame(ioThread.get(), tokenLookupThread)
            assertSame(ioThread.get(), requestThread)
            assertNotSame(callerThread, requestThread)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `executeStream runs token lookup and upstream flow on ioDispatcher`() = runBlocking {
        val ioThread = AtomicReference<Thread>()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "grpc-io-test").also(ioThread::set)
        }
        val ioDispatcher = executor.asCoroutineDispatcher()
        try {
            val callerThread = Thread.currentThread()
            var tokenLookupThread: Thread? = null
            var upstreamThread: Thread? = null
            var collectorThread: Thread? = null
            val tokenStore = object : TokenStore {
                override fun getAccessToken(): String? {
                    tokenLookupThread = Thread.currentThread()
                    return "token"
                }

                override fun getRefreshToken(): String? = null

                override fun saveTokens(accessToken: String, refreshToken: String) = Unit

                override fun clearTokens() = Unit
            }
            val coordinator = TokenRefreshCoordinator(tokenStore, ioDispatcher)
            val runner = GrpcCallRunner(
                ioDispatcher = ioDispatcher,
                tokenRefreshCoordinator = coordinator,
                tokenRefresher = FakeTokenRefresher(),
            )
            val collected = mutableListOf<String>()

            runner.executeStream {
                flow {
                    upstreamThread = Thread.currentThread()
                    emit("a")
                }
            }.collect { item ->
                collectorThread = Thread.currentThread()
                collected += item
            }

            assertEquals(listOf("a"), collected)
            assertNotNull(ioThread.get())
            assertSame(ioThread.get(), tokenLookupThread)
            assertSame(ioThread.get(), upstreamThread)
            assertNotSame(callerThread, upstreamThread)
            assertSame(callerThread, collectorThread)
        } finally {
            executor.shutdownNow()
        }
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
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

        override fun getAccessToken(): String? = currentAccessToken

        override fun getRefreshToken(): String? = currentRefreshToken

        override fun saveTokens(accessToken: String, refreshToken: String) {
            currentAccessToken = accessToken
            currentRefreshToken = refreshToken
        }

        override fun clearTokens() {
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

        override suspend fun refresh(refreshToken: String): Result<RefreshedTokens> {
            refreshCalls.incrementAndGet()
            onRefreshStarted()
            return refreshResult
        }
    }
}
