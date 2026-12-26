package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.CoreCommonModule
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.core.data.remote.AppLanguageProvider
import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.FakeTokenRefresher
import com.example.upk.core.data.remote.FakeTokenStore
import com.example.upk.core.data.remote.RefreshedTokens
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.rest.interceptor.AcceptLanguageInterceptor
import com.example.upk.core.data.remote.rest.interceptor.AuthInterceptor
import com.example.upk.core.data.remote.rest.interceptor.TokenAuthenticator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.DELETE
import retrofit2.http.GET
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext

class RestClientTest {

    @Test
    fun `authenticated RestClient attaches bearer token, refreshes once on 401, and retries with refreshed token`() =
        runBlocking {
            val tokenStore = FakeTokenStore(token = "old")
            val tokenRefresher = FakeTokenRefresher(
                refreshResult = Result.success(
                    RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
                ),
            )
            var attempts = 0

            LoopbackHttpServer {
                attempts++
                if (attempts == 1) {
                    StubHttpResponse(
                        code = 401,
                        reason = "Unauthorized",
                        body = """{"code":"UNAUTHENTICATED","message":"expired"}""",
                    )
                } else {
                    StubHttpResponse(
                        code = 200,
                        reason = "OK",
                        body = """{"data":{"id":7,"name":"Kha"},"message":"ok"}""",
                    )
                }
            }.use { server ->
                val authenticatedRetrofit = createAuthenticatedRetrofit(
                    baseUrl = server.baseUrl,
                    tokenStore = tokenStore,
                    tokenRefresher = tokenRefresher,
                )
                val client = createClientFactory().create(
                    retrofit = authenticatedRetrofit,
                    apiClass = TestRestApi::class.java,
                )

                val result = client.execute { api -> api.getItem() }

                assertEquals(TestItemDto(id = 7, name = "Kha"), result.getOrThrow())
                assertEquals(
                    listOf("Bearer old", "Bearer fresh"),
                    server.recordedRequests.map { it.headers["authorization"] },
                )
                assertEquals(
                    listOf("vi-VN", "vi-VN"),
                    server.recordedRequests.map { it.headers["accept-language"] },
                )
                assertEquals(1, tokenRefresher.refreshCallCount)
                assertEquals(AuthTransport.REST, tokenRefresher.lastRefreshTransport)
            }
        }

    @Test
    fun `unauthenticated RestClient omits bearer token and does not refresh on 401`() = runBlocking {
        val tokenRefresher = FakeTokenRefresher(
            refreshResult = Result.success(
                RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
            ),
        )

        LoopbackHttpServer {
            StubHttpResponse(
                code = 401,
                reason = "Unauthorized",
                body = """{"code":"UNAUTHENTICATED","message":"denied"}""",
            )
        }.use { server ->
            val unauthenticatedRetrofit = createUnauthenticatedRetrofit(
                baseUrl = server.baseUrl,
                languageTag = "vi-VN",
            )
            val client = createClientFactory().create(
                retrofit = unauthenticatedRetrofit,
                apiClass = TestRestApi::class.java,
            )

            val result = client.execute { api -> api.getItem() }

            val error = result.exceptionOrNull() as ApiException
            assertEquals("UNAUTHENTICATED", error.code)
            assertEquals(1, server.recordedRequests.size)
            assertNull(server.recordedRequests.first().headers["authorization"])
            assertEquals("vi-VN", server.recordedRequests.first().headers["accept-language"])
            assertEquals(0, tokenRefresher.refreshCallCount)
        }
    }

    @Test
    fun `authenticated RestClient executeForResponse, executeNoContent, and executeRaw attach bearer token`() =
        runBlocking {
            val tokenStore = FakeTokenStore(token = "valid")
            val tokenRefresher = FakeTokenRefresher(
                refreshResult = Result.success(
                    RefreshedTokens(accessToken = "fresh", refreshToken = "fresh-refresh"),
                ),
            )

            LoopbackHttpServer { request ->
                when (request.path) {
                    "/items" -> StubHttpResponse(
                        code = 200,
                        reason = "OK",
                        body = """{"data":{"id":3,"name":"Upk"},"message":"Loaded"}""",
                        headers = mapOf("ETag" to "\"v3\""),
                    )
                    "/items/1" -> StubHttpResponse(
                        code = 204,
                        reason = "No Content",
                        body = "",
                    )
                    "/raw" -> StubHttpResponse(
                        code = 200,
                        reason = "OK",
                        contentType = "text/plain",
                        body = "raw-payload",
                    )
                    else -> StubHttpResponse(code = 404, reason = "Not Found", body = "")
                }
            }.use { server ->
                val authenticatedRetrofit = createAuthenticatedRetrofit(
                    baseUrl = server.baseUrl,
                    tokenStore = tokenStore,
                    tokenRefresher = tokenRefresher,
                )
                val client = createClientFactory().create(
                    retrofit = authenticatedRetrofit,
                    apiClass = TestRestApi::class.java,
                )

                val envelope = client.executeForResponse { api -> api.getItem() }.getOrThrow()
                val deleted = client.executeNoContent { api -> api.deleteItem() }.getOrThrow()
                val raw = client.executeRaw { api -> api.getRaw() }.getOrThrow()

                assertEquals(TestItemDto(id = 3, name = "Upk"), envelope.data)
                assertEquals("Loaded", envelope.message)
                assertEquals("\"v3\"", envelope.headers["ETag"])
                assertEquals(Unit, deleted)
                assertEquals("raw-payload", raw.body()!!.string())
                assertEquals(
                    listOf("Bearer valid", "Bearer valid", "Bearer valid"),
                    server.recordedRequests.map { it.headers["authorization"] },
                )
            }
        }

    @Test
    fun `unauthenticated RestClient omits bearer token and does not refresh across all methods`() =
        runBlocking {
            LoopbackHttpServer { request ->
                when (request.path) {
                    "/items" -> StubHttpResponse(
                        code = 401,
                        reason = "Unauthorized",
                        body = """{"code":"UNAUTHENTICATED","message":"denied"}""",
                    )
                    "/items/1" -> StubHttpResponse(
                        code = 204,
                        reason = "No Content",
                        body = "",
                    )
                    "/raw" -> StubHttpResponse(
                        code = 200,
                        reason = "OK",
                        contentType = "text/plain",
                        body = "public-raw",
                    )
                    else -> StubHttpResponse(code = 404, reason = "Not Found", body = "")
                }
            }.use { server ->
                val unauthenticatedRetrofit = createUnauthenticatedRetrofit(
                    baseUrl = server.baseUrl,
                    languageTag = "en-US",
                )
                val client = createClientFactory().create(
                    retrofit = unauthenticatedRetrofit,
                    apiClass = TestRestApi::class.java,
                )

                val executeResult = client.execute { api -> api.getItem() }
                val responseResult = client.executeForResponse { api -> api.getItem() }
                val noContentResult = client.executeNoContent { api -> api.deleteItem() }
                val rawResult = client.executeRaw { api -> api.getRaw() }

                assertEquals("UNAUTHENTICATED", (executeResult.exceptionOrNull() as ApiException).code)
                assertEquals("UNAUTHENTICATED", (responseResult.exceptionOrNull() as ApiException).code)
                assertEquals(Unit, noContentResult.getOrThrow())
                assertEquals("public-raw", rawResult.getOrThrow().body()!!.string())
                assertEquals(4, server.recordedRequests.size)
                server.recordedRequests.forEach { recorded ->
                    assertNull(recorded.headers["authorization"])
                    assertEquals("en-US", recorded.headers["accept-language"])
                }
            }
        }

    @Test
    fun `NetworkModule authenticated OkHttpClient shares connectionPool and dispatcher with unauthenticated client`() {
        val tokenStore = FakeTokenStore(token = "valid")
        val coordinator = TokenRefreshCoordinator(
            tokenStore = tokenStore,
            tokenRefresher = FakeTokenRefresher(),
            ioDispatcher = ImmediateDispatcher(),
        )
        val unauthenticatedClient = NetworkModule.provideUnauthenticatedOkHttpClient(
            acceptLanguageInterceptor = AcceptLanguageInterceptor(
                FakeAppLanguageProvider("vi-VN"),
            ),
        )
        val authenticatedClient = NetworkModule.provideAuthenticatedOkHttpClient(
            baseClient = unauthenticatedClient,
            authInterceptor = AuthInterceptor(tokenStore),
            tokenAuthenticator = TokenAuthenticator(coordinator),
        )

        assertSame(unauthenticatedClient.connectionPool, authenticatedClient.connectionPool)
        assertSame(unauthenticatedClient.dispatcher, authenticatedClient.dispatcher)
        assertEquals(
            1,
            authenticatedClient.interceptors.count { it is AcceptLanguageInterceptor },
        )
    }

    private fun createClientFactory(): RestClientFactory = RestClientFactory(
        json = CoreCommonModule.provideJson(),
        ioDispatcher = ImmediateDispatcher(),
    )

    private fun createAuthenticatedRetrofit(
        baseUrl: String,
        tokenStore: FakeTokenStore,
        tokenRefresher: FakeTokenRefresher,
    ): Retrofit {
        val coordinator = TokenRefreshCoordinator(tokenStore, tokenRefresher, ImmediateDispatcher())
        val unauthenticatedClient = NetworkModule.provideUnauthenticatedOkHttpClient(
            acceptLanguageInterceptor = AcceptLanguageInterceptor(
                FakeAppLanguageProvider("vi-VN"),
            ),
        )
        val authenticatedClient = NetworkModule.provideAuthenticatedOkHttpClient(
            baseClient = unauthenticatedClient,
            authInterceptor = AuthInterceptor(tokenStore),
            tokenAuthenticator = TokenAuthenticator(coordinator),
        )
        return createRetrofit(baseUrl, authenticatedClient)
    }

    private fun createUnauthenticatedRetrofit(
        baseUrl: String,
        languageTag: String,
    ): Retrofit {
        val unauthenticatedClient = NetworkModule.provideUnauthenticatedOkHttpClient(
            acceptLanguageInterceptor = AcceptLanguageInterceptor(
                FakeAppLanguageProvider(languageTag),
            ),
        )
        return createRetrofit(baseUrl, unauthenticatedClient)
    }

    private fun createRetrofit(baseUrl: String, okHttpClient: okhttp3.OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(
                CoreCommonModule.provideJson().asConverterFactory("application/json".toMediaType()),
            )
            .build()
    }

    @Serializable
    private data class TestItemDto(val id: Int, val name: String)

    private interface TestRestApi {
        @GET("items")
        suspend fun getItem(): Response<ApiResponseBody.Success<TestItemDto>>

        @DELETE("items/1")
        suspend fun deleteItem(): Response<Unit>

        @GET("raw")
        suspend fun getRaw(): Response<ResponseBody>
    }

    private class FakeAppLanguageProvider(private val tag: String) : AppLanguageProvider {
        override fun getLanguageTag(): String = tag
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }

    private data class RecordedHttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
    )

    private data class StubHttpResponse(
        val code: Int,
        val reason: String,
        val body: String,
        val contentType: String = "application/json",
        val headers: Map<String, String> = emptyMap(),
    )

    private class LoopbackHttpServer(
        private val handler: (RecordedHttpRequest) -> StubHttpResponse,
    ) : Closeable {

        private val serverSocket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        private val running = AtomicBoolean(true)
        val recordedRequests: MutableList<RecordedHttpRequest> =
            Collections.synchronizedList(mutableListOf())
        val baseUrl: String = "http://127.0.0.1:${serverSocket.localPort}/"

        private val acceptThread = Thread(
            {
                while (running.get()) {
                    val socket = try {
                        serverSocket.accept()
                    } catch (_: IOException) {
                        break
                    }
                    handleConnection(socket)
                }
            },
            "loopback-http-test-server",
        ).apply {
            isDaemon = true
            start()
        }

        private fun handleConnection(socket: Socket) {
            socket.use { client ->
                val input = BufferedInputStream(client.getInputStream())
                val requestLine = readAsciiLine(input) ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return

                val headers = linkedMapOf<String, String>()
                while (true) {
                    val line = readAsciiLine(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase()] =
                            line.substring(colon + 1).trim()
                    }
                }

                val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                if (contentLength > 0) {
                    var remaining = contentLength
                    val buffer = ByteArray(minOf(contentLength, 4096))
                    while (remaining > 0) {
                        val read = input.read(buffer, 0, minOf(remaining, buffer.size))
                        if (read <= 0) break
                        remaining -= read
                    }
                }

                val recorded = RecordedHttpRequest(
                    method = parts[0],
                    path = parts[1],
                    headers = headers,
                )
                recordedRequests += recorded

                val stub = handler(recorded)
                val bodyBytes = stub.body.toByteArray(Charsets.UTF_8)
                val responseBuilder = StringBuilder()
                    .append("HTTP/1.1 ").append(stub.code).append(' ').append(stub.reason)
                    .append("\r\n")
                if (bodyBytes.isNotEmpty()) {
                    responseBuilder.append("Content-Type: ").append(stub.contentType).append("\r\n")
                }
                responseBuilder.append("Content-Length: ").append(bodyBytes.size).append("\r\n")
                responseBuilder.append("Connection: close\r\n")
                stub.headers.forEach { (key, value) ->
                    responseBuilder.append(key).append(": ").append(value).append("\r\n")
                }
                responseBuilder.append("\r\n")

                val output = client.getOutputStream()
                output.write(responseBuilder.toString().toByteArray(Charsets.US_ASCII))
                if (bodyBytes.isNotEmpty()) {
                    output.write(bodyBytes)
                }
                output.flush()
            }
        }

        private fun readAsciiLine(input: BufferedInputStream): String? {
            val out = ByteArrayOutputStream()
            while (true) {
                val byte = input.read()
                if (byte == -1) {
                    return if (out.size() == 0) null else out.toString(Charsets.US_ASCII.name())
                }
                if (byte == '\n'.code) break
                if (byte != '\r'.code) {
                    out.write(byte)
                }
            }
            return out.toString(Charsets.US_ASCII.name())
        }

        override fun close() {
            running.set(false)
            try {
                serverSocket.close()
            } catch (_: IOException) {
                // Socket already closed.
            }
            acceptThread.join(1000L)
        }
    }
}
