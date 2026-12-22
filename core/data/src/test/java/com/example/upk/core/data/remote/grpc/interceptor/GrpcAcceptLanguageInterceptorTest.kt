package com.example.upk.core.data.remote.grpc.interceptor

import com.example.upk.core.data.remote.AppLanguageProvider
import com.example.upk.core.data.remote.grpc.GrpcTestSupport.executeThrough
import io.grpc.Metadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GrpcAcceptLanguageInterceptorTest {

    private val traceKey: Metadata.Key<String> = Metadata.Key.of(
        "x-trace",
        Metadata.ASCII_STRING_MARSHALLER,
    )

    private class FakeAppLanguageProvider(var tag: String) : AppLanguageProvider {
        override fun getLanguageTag(): String = tag
    }

    @Test
    fun `sets accept-language metadata from provider`() {
        val interceptor = GrpcAcceptLanguageInterceptor(FakeAppLanguageProvider("vi-VN"))

        val sent = executeThrough(interceptor)

        assertEquals("vi-VN", sent.get(GrpcAcceptLanguageInterceptor.ACCEPT_LANGUAGE_KEY))
    }

    @Test
    fun `replaces existing accept-language metadata without duplicates`() {
        val interceptor = GrpcAcceptLanguageInterceptor(FakeAppLanguageProvider("ja-JP"))
        val initial = Metadata().apply {
            put(GrpcAcceptLanguageInterceptor.ACCEPT_LANGUAGE_KEY, "en-US")
        }

        val sent = executeThrough(interceptor, initial)

        assertEquals(
            listOf("ja-JP"),
            sent.getAll(GrpcAcceptLanguageInterceptor.ACCEPT_LANGUAGE_KEY)?.toList(),
        )
    }

    @Test
    fun `preserves unrelated metadata`() {
        val interceptor = GrpcAcceptLanguageInterceptor(FakeAppLanguageProvider("vi-VN"))
        val initial = Metadata().apply {
            put(traceKey, "t1")
        }

        val sent = executeThrough(interceptor, initial)

        assertEquals("t1", sent.get(traceKey))
        assertEquals("vi-VN", sent.get(GrpcAcceptLanguageInterceptor.ACCEPT_LANGUAGE_KEY))
    }

    @Test
    fun `reads the language on every call`() {
        val provider = FakeAppLanguageProvider("en")
        val interceptor = GrpcAcceptLanguageInterceptor(provider)
        executeThrough(interceptor)

        provider.tag = "vi"
        val sent = executeThrough(interceptor)

        assertEquals("vi", sent.get(GrpcAcceptLanguageInterceptor.ACCEPT_LANGUAGE_KEY))
    }

    @Test
    fun `omits accept-language metadata when language tag is blank`() {
        val interceptor = GrpcAcceptLanguageInterceptor(FakeAppLanguageProvider("   "))

        val sent = executeThrough(interceptor)

        assertNull(sent.get(GrpcAcceptLanguageInterceptor.ACCEPT_LANGUAGE_KEY))
    }
}
