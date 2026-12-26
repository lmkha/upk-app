package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.CoreCommonModule
import com.example.upk.core.common.errors.EmptyErrorBodyException
import com.example.upk.core.common.errors.EmptyResponseBodyException
import com.example.upk.core.common.errors.NonJsonFormatException
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.core.common.network.FieldError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import okhttp3.Headers
import okhttp3.Headers.Companion.headersOf
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

class RestClientExecutionTest {

    data class UserDto(val id: Int, val name: String)

    private val jsonType = "application/json".toMediaType()

    private fun createClient(
        ioDispatcher: CoroutineDispatcher = ImmediateDispatcher(),
        api: FakeApi = FakeApi(),
    ): RestClient<FakeApi> = RestClientImpl(
        api = api,
        json = CoreCommonModule.provideJson(),
        ioDispatcher = ioDispatcher,
    )

    private fun <T> ok(
        body: T?,
        code: Int = 200,
        headers: Headers = Headers.EMPTY,
    ): Response<T> {
        val rawResponse = okhttp3.Response.Builder()
            .request(Request.Builder().url("http://localhost/test").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("OK")
            .headers(headers)
            .build()
        return Response.success(body, rawResponse)
    }

    private fun <T> error(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody(jsonType))

    // ---------- execute ----------

    @Test
    fun `execute unwraps data from success envelope`() = runBlocking {
        val client = createClient()
        val envelope = ApiResponseBody.Success(data = UserDto(7, "Kha"), message = "ok")

        val result = client.execute { api -> api.respond { ok(envelope) } }

        assertEquals(UserDto(7, "Kha"), result.getOrThrow())
    }

    @Test
    fun `execute fails with EmptyResponseBodyException when HTTP 200 body is null`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api -> api.respond { ok(body = null, code = 200) } }

        val exception = result.exceptionOrNull()
        assertTrue(exception is EmptyResponseBodyException)
        assertEquals("HTTP 200: Response body is empty but expected data.", exception!!.message)
    }

    @Test
    fun `execute fails with EmptyResponseBodyException when HTTP 204 body is null`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api -> api.respond { ok(body = null, code = 204) } }

        val exception = result.exceptionOrNull()
        assertTrue(exception is EmptyResponseBodyException)
        assertEquals("HTTP 204: Response body is empty but expected data.", exception!!.message)
    }

    // ---------- executeForResponse ----------

    @Test
    fun `executeForResponse preserves data message status code and headers`() = runBlocking {
        val client = createClient()
        val headers = headersOf("Location", "/api/v1/users/7", "ETag", "\"v1\"")
        val envelope = ApiResponseBody.Success(data = UserDto(7, "Kha"), message = "Created")

        val result = client.executeForResponse { api ->
            api.respond { ok(body = envelope, code = 201, headers = headers) }
        }

        val response = result.getOrThrow()
        assertEquals(UserDto(7, "Kha"), response.data)
        assertEquals("Created", response.message)
        assertEquals(201, response.code)
        assertEquals("/api/v1/users/7", response.headers["Location"])
        assertEquals("\"v1\"", response.headers["ETag"])
    }

    @Test
    fun `executeForResponse fails with EmptyResponseBodyException when body is null`() = runBlocking {
        val client = createClient()

        val result = client.executeForResponse<UserDto> { api ->
            api.respond { ok(body = null, code = 200) }
        }

        val exception = result.exceptionOrNull()
        assertTrue(exception is EmptyResponseBodyException)
        assertEquals("HTTP 200: Response body is empty but expected data.", exception!!.message)
    }

    // ---------- executeNoContent ----------

    @Test
    fun `executeNoContent succeeds with Unit on HTTP 204 with null body`() = runBlocking {
        val client = createClient()

        val result = client.executeNoContent { api -> api.respond { ok(body = null, code = 204) } }

        assertEquals(Unit, result.getOrThrow())
    }

    @Test
    fun `executeNoContent succeeds with Unit on HTTP 200 with Unit body`() = runBlocking {
        val client = createClient()

        val result = client.executeNoContent { api -> api.respond { ok(body = Unit, code = 200) } }

        assertEquals(Unit, result.getOrThrow())
    }

    @Test
    fun `executeNoContent maps non 2xx json error body to ApiException`() = runBlocking {
        val client = createClient()

        val result = client.executeNoContent { api ->
            api.respond { error(404, """{"message":"Not found","code":"NOT_FOUND"}""") }
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("NOT_FOUND", exception.code)
        assertEquals("Not found", exception.message)
    }

    // ---------- executeRaw ----------

    @Test
    fun `executeRaw returns raw Retrofit response without decoding json envelope`() = runBlocking {
        val client = createClient()
        val headers = headersOf("Content-Disposition", "attachment; filename=\"invoice.txt\"")

        val result = client.executeRaw { api ->
            api.respond {
                ok(
                    body = "plain-text-content".toResponseBody("text/plain".toMediaType()),
                    code = 200,
                    headers = headers,
                )
            }
        }

        val response = result.getOrThrow()
        assertEquals(200, response.code())
        assertEquals("attachment; filename=\"invoice.txt\"", response.headers()["Content-Disposition"])
        assertEquals("plain-text-content", response.body()!!.string())
    }

    @Test
    fun `executeRaw parses error body into ApiException on non 2xx response`() = runBlocking {
        val client = createClient()

        val result = client.executeRaw { api ->
            api.respond { error(403, """{"message":"Forbidden","code":"FORBIDDEN"}""") }
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("FORBIDDEN", exception.code)
        assertEquals("Forbidden", exception.message)
    }

    // ---------- Error responses ----------

    @Test
    fun `json error body becomes ApiException with code message and field errors`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api ->
            api.respond {
                error(
                    422,
                    """{"message":"Validation failed","code":"VALIDATION","fieldErrors":[{"field":"name","message":"required"}]}""",
                )
            }
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("VALIDATION", exception.code)
        assertEquals("Validation failed", exception.message)
        assertEquals(listOf(FieldError("name", "required")), exception.fieldErrors)
    }

    @Test
    fun `json error body without optional fields becomes ApiException with defaults`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api ->
            api.respond { error(404, """{"message":"Not found"}""") }
        }

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("Not found", exception.message)
        assertNull(exception.code)
        assertTrue(exception.fieldErrors.isEmpty())
    }

    @Test
    fun `empty error body becomes EmptyErrorBodyException with http code`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api -> api.respond { error(503, "") } }

        val exception = result.exceptionOrNull()
        assertTrue(exception is EmptyErrorBodyException)
        assertTrue(exception!!.message!!.startsWith("HTTP 503: "))
    }

    @Test
    fun `non json error body becomes NonJsonFormatException keeping the body`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api ->
            api.respond { error(502, "<html>Bad Gateway</html>") }
        }

        val exception = result.exceptionOrNull()
        assertTrue(exception is NonJsonFormatException)
        assertTrue(exception!!.message!!.contains("<html>Bad Gateway</html>"))
        assertTrue(exception.cause is SerializationException)
    }

    // ---------- Thrown exceptions ----------

    @Test
    fun `IOException from request becomes failure`() = runBlocking {
        val client = createClient()
        val io = IOException("no network")

        val result = client.execute<UserDto> { api -> api.respond { throw io } }

        assertSame(io, result.exceptionOrNull())
    }

    @Test
    fun `SerializationException from request becomes failure`() = runBlocking {
        val client = createClient()
        val serializationError = SerializationException("bad json")

        val result = client.execute<UserDto> { api -> api.respond { throw serializationError } }

        assertSame(serializationError, result.exceptionOrNull())
    }

    @Test
    fun `CancellationException is rethrown when the coroutine is cancelled`() = runBlocking {
        val client = createClient()

        val deferred = async {
            client.execute<UserDto> { api ->
                api.respond {
                    this@async.cancel()
                    throw CancellationException("cancelled during request")
                }
            }
        }

        try {
            deferred.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // RestClientImpl must not swallow cancellation into a Result.failure
        }
    }

    @Test
    fun `CancellationException without actual cancellation is reported as failure`() = runBlocking {
        val client = createClient()

        val result = client.execute<UserDto> { api ->
            api.respond { throw CancellationException("spurious") }
        }

        assertTrue(result.exceptionOrNull() is CancellationException)
    }

    // ---------- Dispatcher offloading ----------

    @Test
    fun `execute runs request and error parsing on ioDispatcher`() = runBlocking {
        val ioThread = AtomicReference<Thread>()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "rest-call-io-test").also(ioThread::set)
        }
        val ioDispatcher = executor.asCoroutineDispatcher()
        try {
            val callerThread = Thread.currentThread()
            var requestThread: Thread? = null
            var errorBodyReadThread: Thread? = null
            val client = createClient(ioDispatcher)
            val errorBytes = """{"message":"Bad request","code":"BAD_REQUEST"}"""
            val recordingErrorBody = object : ResponseBody() {
                override fun contentType(): MediaType = jsonType
                override fun contentLength(): Long = -1L
                override fun source(): BufferedSource {
                    errorBodyReadThread = Thread.currentThread()
                    return Buffer().writeUtf8(errorBytes)
                }
            }

            val result = client.execute<UserDto> { api ->
                api.respond {
                    requestThread = Thread.currentThread()
                    Response.error(400, recordingErrorBody)
                }
            }

            val exception = result.exceptionOrNull() as ApiException
            assertEquals("BAD_REQUEST", exception.code)
            assertEquals("Bad request", exception.message)
            assertNotNull(ioThread.get())
            assertSame(ioThread.get(), requestThread)
            assertSame(ioThread.get(), errorBodyReadThread)
            assertNotSame(callerThread, requestThread)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `executeNoContent runs request on ioDispatcher`() = runBlocking {
        val ioThread = AtomicReference<Thread>()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "rest-call-io-test").also(ioThread::set)
        }
        val ioDispatcher = executor.asCoroutineDispatcher()
        try {
            val callerThread = Thread.currentThread()
            var requestThread: Thread? = null
            val client = createClient(ioDispatcher)

            val result = client.executeNoContent { api ->
                api.respond {
                    requestThread = Thread.currentThread()
                    ok(body = null, code = 204)
                }
            }

            assertEquals(Unit, result.getOrThrow())
            assertNotNull(ioThread.get())
            assertSame(ioThread.get(), requestThread)
            assertNotSame(callerThread, requestThread)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `executeRaw runs request and error parsing on ioDispatcher`() = runBlocking {
        val ioThread = AtomicReference<Thread>()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "rest-call-io-test").also(ioThread::set)
        }
        val ioDispatcher = executor.asCoroutineDispatcher()
        try {
            val callerThread = Thread.currentThread()
            var requestThread: Thread? = null
            var errorBodyReadThread: Thread? = null
            val client = createClient(ioDispatcher)
            val errorBytes = """{"message":"Forbidden","code":"FORBIDDEN"}"""
            val recordingErrorBody = object : ResponseBody() {
                override fun contentType(): MediaType = jsonType
                override fun contentLength(): Long = -1L
                override fun source(): BufferedSource {
                    errorBodyReadThread = Thread.currentThread()
                    return Buffer().writeUtf8(errorBytes)
                }
            }

            val result = client.executeRaw { api ->
                api.respond {
                    requestThread = Thread.currentThread()
                    Response.error(403, recordingErrorBody)
                }
            }

            val exception = result.exceptionOrNull() as ApiException
            assertEquals("FORBIDDEN", exception.code)
            assertEquals("Forbidden", exception.message)
            assertNotNull(ioThread.get())
            assertSame(ioThread.get(), requestThread)
            assertSame(ioThread.get(), errorBodyReadThread)
            assertNotSame(callerThread, requestThread)
        } finally {
            executor.shutdownNow()
        }
    }

    private class FakeApi {
        suspend fun <T> respond(block: suspend () -> Response<T>): Response<T> = block()
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }
}
