package com.example.upk.core.data.remote.rest.interceptor

import com.example.upk.core.data.remote.FakeTokenStore
import com.example.upk.core.data.remote.rest.OkHttpTestSupport.executeThrough
import com.example.upk.core.data.remote.rest.OkHttpTestSupport.request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInterceptorTest {

    @Test
    fun `adds bearer header when access token exists`() {
        val interceptor = AuthInterceptor(FakeTokenStore(token = "abc123"))

        val sent = executeThrough(interceptor)

        assertEquals("Bearer abc123", sent.header("Authorization"))
    }

    @Test
    fun `adds no header when access token is null`() {
        val interceptor = AuthInterceptor(FakeTokenStore(token = null))

        val sent = executeThrough(interceptor)

        assertNull(sent.header("Authorization"))
    }

    @Test
    fun `adds no header when access token is empty`() {
        val interceptor = AuthInterceptor(FakeTokenStore(token = ""))

        val sent = executeThrough(interceptor)

        assertNull(sent.header("Authorization"))
    }

    @Test
    fun `keeps other headers and url untouched`() {
        val interceptor = AuthInterceptor(FakeTokenStore(token = "abc123"))
        val original = request { header("X-Trace", "t1") }

        val sent = executeThrough(interceptor, original)

        assertEquals(original.url, sent.url)
        assertEquals("t1", sent.header("X-Trace"))
    }

    @Test
    fun `reads the token on every request so a refreshed token is picked up`() {
        val tokenStore = FakeTokenStore(token = "old")
        val interceptor = AuthInterceptor(tokenStore)
        executeThrough(interceptor)

        tokenStore.token = "new"
        val sent = executeThrough(interceptor)

        assertEquals("Bearer new", sent.header("Authorization"))
    }
}
