package com.example.upk.auth.data.remote.grpc

import com.example.upk.auth.data.remote.RefreshTokenDto
import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.FieldError
import com.example.upk.core.grpcproto.auth.v1.AuthServiceGrpcKt
import com.example.upk.core.grpcproto.auth.v1.RefreshTokenRequest
import com.example.upk.core.grpcproto.auth.v1.RefreshTokenResponse
import com.example.upk.core.grpcproto.auth.v1.refreshTokenResponse
import com.google.protobuf.Any as ProtoAny
import com.google.rpc.BadRequest
import com.google.rpc.ErrorInfo
import com.google.rpc.LocalizedMessage
import com.google.rpc.Status as RpcStatus
import io.grpc.Metadata
import io.grpc.Status as GrpcStatus
import io.grpc.inprocess.InProcessChannelBuilder
import io.grpc.inprocess.InProcessServerBuilder
import io.grpc.testing.GrpcCleanupRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class GrpcAuthRemoteDataSourceImplTest {

    @get:Rule
    val grpcCleanup: GrpcCleanupRule = GrpcCleanupRule()

    private val statusDetailsKey: Metadata.Key<ByteArray> = Metadata.Key.of(
        "grpc-status-details-bin",
        Metadata.BINARY_BYTE_MARSHALLER,
    )

    // ---------- Success and validation ----------

    @Test
    fun `refreshToken sends refresh token request and maps response to dto`() = runBlocking {
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "new-access"
                refreshToken = "new-refresh"
            }
        }
        val dataSource = createDataSource(service)

        val result = dataSource.refreshToken("old-refresh")

        assertEquals(
            RefreshTokenDto(
                accessToken = "new-access",
                refreshToken = "new-refresh",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, service.callCount)
        assertEquals("old-refresh", service.lastRequest?.refreshToken)
    }

    @Test
    fun `refreshToken fails when response has blank access token`() = runBlocking {
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "   "
                refreshToken = "new-refresh"
            }
        }
        val dataSource = createDataSource(service)

        val result = dataSource.refreshToken("old-refresh")

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, service.callCount)
    }

    @Test
    fun `refreshToken fails when response has blank refresh token`() = runBlocking {
        val service = FakeAuthService {
            refreshTokenResponse {
                accessToken = "new-access"
                refreshToken = ""
            }
        }
        val dataSource = createDataSource(service)

        val result = dataSource.refreshToken("old-refresh")

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, service.callCount)
    }

    // ---------- Error mapping and retry policy ----------

    @Test
    fun `refreshToken maps Google Rich Error Model trailer to ApiException`() = runBlocking {
        val errorInfo = ErrorInfo.newBuilder()
            .setReason("REFRESH_TOKEN_INVALID")
            .build()
        val localized = LocalizedMessage.newBuilder()
            .setLocale("en-US")
            .setMessage("Refresh token is invalid")
            .build()
        val badRequest = BadRequest.newBuilder()
            .addFieldViolations(
                BadRequest.FieldViolation.newBuilder()
                    .setField("refresh_token")
                    .setDescription("malformed token"),
            )
            .build()
        val rpcStatus = RpcStatus.newBuilder()
            .setCode(GrpcStatus.Code.INVALID_ARGUMENT.value())
            .setMessage("developer message")
            .addDetails(
                ProtoAny.newBuilder()
                    .setTypeUrl("type.googleapis.com/google.rpc.ErrorInfo")
                    .setValue(errorInfo.toByteString())
                    .build(),
            )
            .addDetails(
                ProtoAny.newBuilder()
                    .setTypeUrl("type.googleapis.com/google.rpc.LocalizedMessage")
                    .setValue(localized.toByteString())
                    .build(),
            )
            .addDetails(
                ProtoAny.newBuilder()
                    .setTypeUrl("type.googleapis.com/google.rpc.BadRequest")
                    .setValue(badRequest.toByteString())
                    .build(),
            )
            .build()
        val trailers = Metadata().apply {
            put(statusDetailsKey, rpcStatus.toByteArray())
        }
        val service = FakeAuthService {
            throw GrpcStatus.INVALID_ARGUMENT
                .withDescription("transport description")
                .asException(trailers)
        }
        val dataSource = createDataSource(service)

        val result = dataSource.refreshToken("bad-token")

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("REFRESH_TOKEN_INVALID", exception.code)
        assertEquals("Refresh token is invalid", exception.message)
        assertEquals(
            listOf(FieldError(field = "refresh_token", message = "malformed token")),
            exception.fieldErrors,
        )
        assertEquals(1, service.callCount)
    }

    @Test
    fun `refreshToken maps UNAUTHENTICATED without retrying`() = runBlocking {
        val service = FakeAuthService {
            throw GrpcStatus.UNAUTHENTICATED
                .withDescription("refresh expired")
                .asException()
        }
        val dataSource = createDataSource(service)

        val result = dataSource.refreshToken("expired-refresh")

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAUTHENTICATED", exception.code)
        assertEquals("refresh expired", exception.message)
        assertEquals(1, service.callCount)
    }

    @Test
    fun `refreshToken maps UNAVAILABLE fallback status to ApiException`() = runBlocking {
        val service = FakeAuthService {
            throw GrpcStatus.UNAVAILABLE
                .withDescription("auth service unavailable")
                .asException()
        }
        val dataSource = createDataSource(service)

        val result = dataSource.refreshToken("old-refresh")

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("UNAVAILABLE", exception.code)
        assertEquals("auth service unavailable", exception.message)
        assertEquals(1, service.callCount)
    }

    // ---------- Cancellation ----------

    @Test
    fun `refreshToken rethrows CancellationException when coroutine is cancelled`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val service = FakeAuthService {
            started.complete(Unit)
            gate.await()
            refreshTokenResponse {
                accessToken = "new-access"
                refreshToken = "new-refresh"
            }
        }
        val dataSource = createDataSource(service)

        val deferred = async {
            dataSource.refreshToken("old-refresh")
        }
        started.await()
        deferred.cancel(CancellationException("client cancelled"))

        try {
            deferred.await()
            fail("expected CancellationException")
        } catch (_: CancellationException) {
            // Expected cancellation propagation
        } finally {
            gate.complete(Unit)
        }
    }

    private fun createDataSource(service: FakeAuthService): GrpcAuthRemoteDataSourceImpl {
        val serverName = InProcessServerBuilder.generateName()
        val server = grpcCleanup.register(
            InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(service)
                .build()
                .start(),
        )
        val channel = grpcCleanup.register(
            InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .build(),
        )
        checkNotNull(server)
        val stub = AuthServiceGrpcKt.AuthServiceCoroutineStub(channel)
        return GrpcAuthRemoteDataSourceImpl(stub, ImmediateDispatcher())
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }

    private class FakeAuthService(
        private val handler: suspend (RefreshTokenRequest) -> RefreshTokenResponse,
    ) : AuthServiceGrpcKt.AuthServiceCoroutineImplBase() {

        var callCount: Int = 0
            private set

        var lastRequest: RefreshTokenRequest? = null
            private set

        override suspend fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse {
            callCount++
            lastRequest = request
            return handler(request)
        }
    }
}
