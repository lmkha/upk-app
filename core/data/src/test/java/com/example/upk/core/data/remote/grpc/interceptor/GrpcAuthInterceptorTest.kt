package com.example.upk.core.data.remote.grpc.interceptor

import com.example.upk.core.data.remote.FakeTokenProvider
import com.example.upk.core.data.remote.grpc.GrpcTestSupport.executeThrough
import com.example.upk.core.data.remote.grpc.SKIP_AUTH_CALL_OPTION
import com.example.upk.core.data.remote.grpc.withoutAuth
import io.grpc.CallOptions
import io.grpc.Channel
import io.grpc.Metadata
import io.grpc.inprocess.InProcessChannelBuilder
import io.grpc.inprocess.InProcessServerBuilder
import io.grpc.kotlin.AbstractCoroutineStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrpcAuthInterceptorTest {

    private val traceKey: Metadata.Key<String> = Metadata.Key.of(
        "x-trace",
        Metadata.ASCII_STRING_MARSHALLER,
    )

    @Test
    fun `adds bearer authorization metadata when access token exists`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = "abc123"))

        val sent = executeThrough(interceptor)

        assertEquals("Bearer abc123", sent.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
    }

    @Test
    fun `adds no authorization metadata when access token is null`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = null))

        val sent = executeThrough(interceptor)

        assertNull(sent.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
    }

    @Test
    fun `adds no authorization metadata when access token is empty`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = ""))

        val sent = executeThrough(interceptor)

        assertNull(sent.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
    }

    @Test
    fun `replaces existing authorization metadata without duplicates`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = "fresh"))
        val initial = Metadata().apply {
            put(GrpcAuthInterceptor.AUTHORIZATION_KEY, "Bearer stale")
        }

        val sent = executeThrough(interceptor, initial)

        assertEquals(
            listOf("Bearer fresh"),
            sent.getAll(GrpcAuthInterceptor.AUTHORIZATION_KEY)?.toList(),
        )
    }

    @Test
    fun `preserves unrelated metadata`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = "abc123"))
        val initial = Metadata().apply {
            put(traceKey, "t1")
        }

        val sent = executeThrough(interceptor, initial)

        assertEquals("t1", sent.get(traceKey))
        assertEquals("Bearer abc123", sent.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
    }

    @Test
    fun `reads the token on every call so a refreshed token is picked up`() {
        val tokenProvider = FakeTokenProvider(token = "old")
        val interceptor = GrpcAuthInterceptor(tokenProvider)
        executeThrough(interceptor)

        tokenProvider.token = "new"
        val sent = executeThrough(interceptor)

        assertEquals("Bearer new", sent.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
    }

    @Test
    fun `skips authorization metadata when skip auth call option is enabled`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = "abc123"))
        val initial = Metadata().apply {
            put(traceKey, "t1")
        }
        val callOptions = CallOptions.DEFAULT.withOption(SKIP_AUTH_CALL_OPTION, true)

        val sent = executeThrough(interceptor, initialHeaders = initial, callOptions = callOptions)

        assertEquals("t1", sent.get(traceKey))
        assertNull(sent.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
    }

    @Test
    fun `withoutAuth skips authorization metadata without mutating the original stub`() {
        val interceptor = GrpcAuthInterceptor(FakeTokenProvider(token = "abc123"))
        val channel = InProcessChannelBuilder.forName(InProcessServerBuilder.generateName())
            .directExecutor()
            .build()

        try {
            val stub = TestStub(channel)
            val publicStub = stub.withoutAuth()

            assertFalse(stub.callOptions.getOption(SKIP_AUTH_CALL_OPTION))
            assertTrue(publicStub.callOptions.getOption(SKIP_AUTH_CALL_OPTION))

            val publicHeaders = executeThrough(interceptor, callOptions = publicStub.callOptions)
            val authHeaders = executeThrough(interceptor, callOptions = stub.callOptions)

            assertNull(publicHeaders.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
            assertEquals("Bearer abc123", authHeaders.get(GrpcAuthInterceptor.AUTHORIZATION_KEY))
        } finally {
            channel.shutdownNow()
        }
    }

    private class TestStub(
        channel: Channel,
        callOptions: CallOptions = CallOptions.DEFAULT,
    ) : AbstractCoroutineStub<TestStub>(channel, callOptions) {
        override fun build(channel: Channel, callOptions: CallOptions): TestStub =
            TestStub(channel, callOptions)
    }
}
