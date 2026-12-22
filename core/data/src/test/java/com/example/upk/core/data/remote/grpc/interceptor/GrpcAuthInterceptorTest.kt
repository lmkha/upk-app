package com.example.upk.core.data.remote.grpc.interceptor

import com.example.upk.core.data.remote.FakeTokenProvider
import com.example.upk.core.data.remote.grpc.GrpcTestSupport.executeThrough
import io.grpc.Metadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
