package com.example.upk.core.data.remote.grpc

import com.example.upk.core.common.network.ApiException
import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.FakeTokenProvider
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.grpc.interceptor.GrpcAuthInterceptor
import io.grpc.CallOptions
import io.grpc.Channel
import io.grpc.Status as GrpcStatus
import io.grpc.kotlin.AbstractCoroutineStub
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class GrpcServiceClientTest {

    @Test
    fun `executeAuthenticated attaches bearer token, refreshes once on UNAUTHENTICATED, and uses refreshed token on retry`() =
        runBlocking {
            val tokenProvider = FakeTokenProvider(token = "old", refreshResult = "fresh")
            val coordinator = TokenRefreshCoordinator(tokenProvider, ImmediateDispatcher())
            val factory = GrpcServiceClientFactory(
                ioDispatcher = ImmediateDispatcher(),
                authInterceptor = GrpcAuthInterceptor(tokenProvider),
                tokenRefreshCoordinator = coordinator,
            )
            val seenAuthHeaders = mutableListOf<String?>()

            GrpcTestSupport.startEchoServer().use { echo ->
                val rawStub = TestStub(channel = echo.managedChannel)
                val client = factory.create(rawStub)
                var attempts = 0

                val result = client.executeAuthenticated { stub ->
                    attempts++
                    val headers = echo.callEchoOn(stub.channel)
                    seenAuthHeaders += headers.get(GrpcAuthInterceptor.AUTHORIZATION_KEY)
                    if (attempts == 1) {
                        throw GrpcStatus.UNAUTHENTICATED.withDescription("expired").asException()
                    }
                    "ok"
                }

                assertEquals("ok", result.getOrThrow())
                assertEquals(listOf("Bearer old", "Bearer fresh"), seenAuthHeaders)
                assertEquals(1, tokenProvider.refreshCallCount)
                assertEquals(AuthTransport.GRPC, tokenProvider.lastRefreshTransport)
                assertNull(echo.callEchoOn(rawStub.channel).get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
            }
        }

    @Test
    fun `executeUnauthenticated omits bearer token and does not refresh on UNAUTHENTICATED`() =
        runBlocking {
            val tokenProvider = FakeTokenProvider(token = "valid", refreshResult = "fresh")
            val coordinator = TokenRefreshCoordinator(tokenProvider, ImmediateDispatcher())
            val factory = GrpcServiceClientFactory(
                ioDispatcher = ImmediateDispatcher(),
                authInterceptor = GrpcAuthInterceptor(tokenProvider),
                tokenRefreshCoordinator = coordinator,
            )

            GrpcTestSupport.startEchoServer().use { echo ->
                val client = factory.create(TestStub(channel = echo.managedChannel))
                var sentAuthHeader: String? = "unset"
                var attempts = 0

                val result = client.executeUnauthenticated<String> { stub ->
                    attempts++
                    sentAuthHeader = echo.callEchoOn(stub.channel).get(GrpcAuthInterceptor.AUTHORIZATION_KEY)
                    throw GrpcStatus.UNAUTHENTICATED.withDescription("denied").asException()
                }

                val error = result.exceptionOrNull() as ApiException
                assertEquals("UNAUTHENTICATED", error.code)
                assertNull(sentAuthHeader)
                assertEquals(1, attempts)
                assertEquals(0, tokenProvider.refreshCallCount)
            }
        }

    @Test
    fun `executeStreamAuthenticated attaches bearer token and retries once on UNAUTHENTICATED before first emission`() =
        runBlocking {
            val tokenProvider = FakeTokenProvider(token = "old", refreshResult = "fresh")
            val coordinator = TokenRefreshCoordinator(tokenProvider, ImmediateDispatcher())
            val factory = GrpcServiceClientFactory(
                ioDispatcher = ImmediateDispatcher(),
                authInterceptor = GrpcAuthInterceptor(tokenProvider),
                tokenRefreshCoordinator = coordinator,
            )
            val seenAuthHeaders = mutableListOf<String?>()

            GrpcTestSupport.startEchoServer().use { echo ->
                val client = factory.create(TestStub(channel = echo.managedChannel))
                var attempts = 0

                val items = client.executeStreamAuthenticated { stub ->
                    attempts++
                    flow {
                        seenAuthHeaders += echo.callEchoOn(stub.channel).get(
                            GrpcAuthInterceptor.AUTHORIZATION_KEY,
                        )
                        if (attempts == 1) {
                            throw GrpcStatus.UNAUTHENTICATED.withDescription("expired").asException()
                        }
                        emit("item")
                    }
                }.toList()

                assertEquals(listOf("item"), items)
                assertEquals(listOf("Bearer old", "Bearer fresh"), seenAuthHeaders)
                assertEquals(1, tokenProvider.refreshCallCount)
                assertEquals(AuthTransport.GRPC, tokenProvider.lastRefreshTransport)
            }
        }

    @Test
    fun `executeStreamUnauthenticated omits bearer token and does not refresh on UNAUTHENTICATED`() =
        runBlocking {
            val tokenProvider = FakeTokenProvider(token = "valid", refreshResult = "fresh")
            val coordinator = TokenRefreshCoordinator(tokenProvider, ImmediateDispatcher())
            val factory = GrpcServiceClientFactory(
                ioDispatcher = ImmediateDispatcher(),
                authInterceptor = GrpcAuthInterceptor(tokenProvider),
                tokenRefreshCoordinator = coordinator,
            )

            GrpcTestSupport.startEchoServer().use { echo ->
                val client = factory.create(TestStub(channel = echo.managedChannel))
                var sentAuthHeader: String? = "unset"
                var attempts = 0

                try {
                    client.executeStreamUnauthenticated<String> { stub ->
                        attempts++
                        flow {
                            sentAuthHeader = echo.callEchoOn(stub.channel).get(
                                GrpcAuthInterceptor.AUTHORIZATION_KEY,
                            )
                            throw GrpcStatus.UNAUTHENTICATED.withDescription("denied").asException()
                        }
                    }.toList()
                    fail("expected ApiException")
                } catch (expected: ApiException) {
                    assertEquals("UNAUTHENTICATED", expected.code)
                }

                assertNull(sentAuthHeader)
                assertEquals(1, attempts)
                assertEquals(0, tokenProvider.refreshCallCount)
            }
        }

    @Test
    fun `UnauthenticatedGrpcClient omits bearer token and does not refresh for unary and streaming calls`() =
        runBlocking {
            val factory = UnauthenticatedGrpcClientFactory(
                ioDispatcher = ImmediateDispatcher(),
            )

            GrpcTestSupport.startEchoServer().use { echo ->
                val client = factory.create(TestStub(channel = echo.managedChannel))
                var unaryAuthHeader: String? = "unset"
                var unaryAttempts = 0

                val unaryResult = client.execute<String> { stub ->
                    unaryAttempts++
                    unaryAuthHeader = echo.callEchoOn(stub.channel).get(
                        GrpcAuthInterceptor.AUTHORIZATION_KEY,
                    )
                    throw GrpcStatus.UNAUTHENTICATED.withDescription("denied").asException()
                }

                assertEquals("UNAUTHENTICATED", (unaryResult.exceptionOrNull() as ApiException).code)
                assertNull(unaryAuthHeader)
                assertEquals(1, unaryAttempts)

                var streamAuthHeader: String? = "unset"
                var streamAttempts = 0

                try {
                    client.executeStream<String> { stub ->
                        streamAttempts++
                        flow {
                            streamAuthHeader = echo.callEchoOn(stub.channel).get(
                                GrpcAuthInterceptor.AUTHORIZATION_KEY,
                            )
                            throw GrpcStatus.UNAUTHENTICATED.withDescription("denied").asException()
                        }
                    }.toList()
                    fail("expected ApiException")
                } catch (expected: ApiException) {
                    assertEquals("UNAUTHENTICATED", expected.code)
                }

                assertNull(streamAuthHeader)
                assertEquals(1, streamAttempts)
            }
        }

    private class TestStub(
        channel: Channel,
        callOptions: CallOptions = CallOptions.DEFAULT,
    ) : AbstractCoroutineStub<TestStub>(channel, callOptions) {
        override fun build(channel: Channel, callOptions: CallOptions): TestStub =
            TestStub(channel, callOptions)
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }
}
