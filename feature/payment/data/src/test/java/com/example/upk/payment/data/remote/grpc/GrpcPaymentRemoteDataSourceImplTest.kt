package com.example.upk.payment.data.remote.grpc

import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.FieldError
import com.example.upk.core.data.remote.AuthTransport
import com.example.upk.core.data.remote.TokenProvider
import com.example.upk.core.data.remote.TokenRefreshCoordinator
import com.example.upk.core.data.remote.grpc.interceptor.GrpcAuthInterceptor
import com.example.upk.core.grpcproto.payment.v1.CreateBindingRequest
import com.example.upk.core.grpcproto.payment.v1.CreateBindingResponse
import com.example.upk.core.grpcproto.payment.v1.GetAvailablePaymentProvidersRequest
import com.example.upk.core.grpcproto.payment.v1.GetAvailablePaymentProvidersResponse
import com.example.upk.core.grpcproto.payment.v1.PaymentServiceGrpcKt
import com.example.upk.core.grpcproto.payment.v1.createBindingResponse
import com.example.upk.core.grpcproto.payment.v1.getAvailablePaymentProvidersResponse
import com.example.upk.core.grpcproto.payment.v1.paymentProvider
import com.example.upk.payment.data.remote.CreateBindingDefaults
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.google.protobuf.Any as ProtoAny
import com.google.rpc.BadRequest
import com.google.rpc.ErrorInfo
import com.google.rpc.LocalizedMessage
import com.google.rpc.Status as RpcStatus
import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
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
import java.util.Collections
import kotlin.coroutines.CoroutineContext

class GrpcPaymentRemoteDataSourceImplTest {

    @get:Rule
    val grpcCleanup: GrpcCleanupRule = GrpcCleanupRule()

    private val statusDetailsKey: Metadata.Key<ByteArray> = Metadata.Key.of(
        "grpc-status-details-bin",
        Metadata.BINARY_BYTE_MARSHALLER,
    )

    private val authorizationKey: Metadata.Key<String> = Metadata.Key.of(
        "authorization",
        Metadata.ASCII_STRING_MARSHALLER,
    )

    // ---------- createBinding ----------

    @Test
    fun `createBinding sends default binding request and maps response to dto`() = runBlocking {
        val service = FakePaymentService(
            onCreateBinding = {
                createBindingResponse {
                    customerId = "cus_123"
                    clientSecret = "pi_secret_123"
                    ephemeralKeySecret = "ek_secret_123"
                }
            },
        )
        val harness = createHarness(service)

        val result = harness.dataSource.createBinding()

        assertEquals(
            CreatePaymentBindingDto(
                customerId = "cus_123",
                clientSecret = "pi_secret_123",
                ephemeralKeySecret = "ek_secret_123",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, service.createBindingCallCount)
        val capturedRequest = service.lastCreateBindingRequest
        assertEquals(CreateBindingDefaults.METHOD, capturedRequest?.method)
        assertEquals(CreateBindingDefaults.USER_ID, capturedRequest?.userId)
        assertEquals(CreateBindingDefaults.EMAIL, capturedRequest?.email)
        assertEquals(CreateBindingDefaults.BINDING_TYPE, capturedRequest?.bindingType)
        assertEquals(CreateBindingDefaults.BINDING_MODE, capturedRequest?.bindingMode)
        assertEquals(CreateBindingDefaults.DEVICE_TYPE, capturedRequest?.deviceType)
        assertEquals(CreateBindingDefaults.IS_DEFAULT, capturedRequest?.isDefault)
    }

    @Test
    fun `createBinding fails when response has blank client secret`() = runBlocking {
        val service = FakePaymentService(
            onCreateBinding = {
                createBindingResponse {
                    customerId = "cus_123"
                    clientSecret = "   "
                    ephemeralKeySecret = "ek_secret_123"
                }
            },
        )
        val harness = createHarness(service)

        val result = harness.dataSource.createBinding()

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, service.createBindingCallCount)
    }

    @Test
    fun `createBinding fails when response has blank customer id`() = runBlocking {
        val service = FakePaymentService(
            onCreateBinding = {
                createBindingResponse {
                    customerId = ""
                    clientSecret = "pi_secret_123"
                    ephemeralKeySecret = "ek_secret_123"
                }
            },
        )
        val harness = createHarness(service)

        val result = harness.dataSource.createBinding()

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, service.createBindingCallCount)
    }

    // ---------- Auth refresh and retry ----------

    @Test
    fun `createBinding refreshes token via GRPC transport and retries once on UNAUTHENTICATED`() =
        runBlocking {
            val tokenProvider = FakeTokenProvider(
                initialToken = "expired-token",
                refreshResult = "fresh-token",
            )
            var attempts = 0
            val service = FakePaymentService(
                onCreateBinding = {
                    attempts++
                    if (attempts == 1) {
                        throw GrpcStatus.UNAUTHENTICATED
                            .withDescription("token expired")
                            .asException()
                    }
                    createBindingResponse {
                        customerId = "cus_123"
                        clientSecret = "pi_secret_123"
                        ephemeralKeySecret = "ek_secret_123"
                    }
                },
            )
            val harness = createHarness(service, tokenProvider)

            val result = harness.dataSource.createBinding()

            assertEquals(
                CreatePaymentBindingDto(
                    customerId = "cus_123",
                    clientSecret = "pi_secret_123",
                    ephemeralKeySecret = "ek_secret_123",
                ),
                result.getOrThrow(),
            )
            assertEquals(
                listOf("Bearer expired-token", "Bearer fresh-token"),
                harness.receivedAuthHeaders.toList(),
            )
            assertEquals(2, service.createBindingCallCount)
            assertEquals(1, tokenProvider.refreshCallCount)
            assertEquals(AuthTransport.GRPC, tokenProvider.lastRefreshTransport)
            assertEquals(0, tokenProvider.clearCallCount)
        }

    @Test
    fun `createBinding clears tokens and fails without retrying when refresh returns null`() =
        runBlocking {
            val tokenProvider = FakeTokenProvider(
                initialToken = "expired-token",
                refreshResult = null,
            )
            val service = FakePaymentService(
                onCreateBinding = {
                    throw GrpcStatus.UNAUTHENTICATED
                        .withDescription("session expired")
                        .asException()
                },
            )
            val harness = createHarness(service, tokenProvider)

            val result = harness.dataSource.createBinding()

            val exception = result.exceptionOrNull() as ApiException
            assertEquals("UNAUTHENTICATED", exception.code)
            assertEquals("session expired", exception.message)
            assertEquals(1, service.createBindingCallCount)
            assertEquals(1, tokenProvider.refreshCallCount)
            assertEquals(AuthTransport.GRPC, tokenProvider.lastRefreshTransport)
            assertEquals(1, tokenProvider.clearCallCount)
        }

    // ---------- Error mapping ----------

    @Test
    fun `createBinding maps Google Rich Error Model trailer to ApiException`() = runBlocking {
        val errorInfo = ErrorInfo.newBuilder()
            .setReason("PAYMENT_BINDING_INVALID")
            .build()
        val localized = LocalizedMessage.newBuilder()
            .setLocale("en-US")
            .setMessage("Binding request is invalid")
            .build()
        val badRequest = BadRequest.newBuilder()
            .addFieldViolations(
                BadRequest.FieldViolation.newBuilder()
                    .setField("email")
                    .setDescription("invalid email format"),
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
        val service = FakePaymentService(
            onCreateBinding = {
                throw GrpcStatus.INVALID_ARGUMENT
                    .withDescription("transport description")
                    .asException(trailers)
            },
        )
        val harness = createHarness(service)

        val result = harness.dataSource.createBinding()

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("PAYMENT_BINDING_INVALID", exception.code)
        assertEquals("Binding request is invalid", exception.message)
        assertEquals(
            listOf(FieldError(field = "email", message = "invalid email format")),
            exception.fieldErrors,
        )
        assertEquals(1, service.createBindingCallCount)
    }

    // ---------- getAvailablePaymentProviders ----------

    @Test
    fun `getAvailablePaymentProviders maps repeated providers to dtos`() = runBlocking {
        val service = FakePaymentService(
            onGetAvailablePaymentProviders = {
                getAvailablePaymentProvidersResponse {
                    providers.add(
                        paymentProvider {
                            id = "prov_1"
                            name = "Stripe"
                            code = "STRIPE"
                            logo = "https://example.com/stripe.png"
                            priority = 1
                            isDefault = true
                            description = "Credit and debit cards"
                            status = "ACTIVE"
                        },
                    )
                    providers.add(
                        paymentProvider {
                            id = "prov_2"
                            name = "PayPal"
                            code = "PAYPAL"
                            logo = "https://example.com/paypal.png"
                            priority = 2
                            isDefault = false
                            description = "Digital wallet"
                            status = "ACTIVE"
                        },
                    )
                }
            },
        )
        val harness = createHarness(service)

        val result = harness.dataSource.getAvailablePaymentProviders()

        assertEquals(
            listOf(
                PaymentProviderDto(
                    id = "prov_1",
                    name = "Stripe",
                    code = "STRIPE",
                    logo = "https://example.com/stripe.png",
                    priority = 1,
                    isDefault = true,
                    description = "Credit and debit cards",
                    status = "ACTIVE",
                ),
                PaymentProviderDto(
                    id = "prov_2",
                    name = "PayPal",
                    code = "PAYPAL",
                    logo = "https://example.com/paypal.png",
                    priority = 2,
                    isDefault = false,
                    description = "Digital wallet",
                    status = "ACTIVE",
                ),
            ),
            result.getOrThrow(),
        )
        assertEquals(1, service.getAvailablePaymentProvidersCallCount)
    }

    @Test
    fun `getAvailablePaymentProviders returns empty list when response has no providers`() =
        runBlocking {
            val service = FakePaymentService(
                onGetAvailablePaymentProviders = {
                    getAvailablePaymentProvidersResponse {}
                },
            )
            val harness = createHarness(service)

            val result = harness.dataSource.getAvailablePaymentProviders()

            assertEquals(emptyList<PaymentProviderDto>(), result.getOrThrow())
            assertEquals(1, service.getAvailablePaymentProvidersCallCount)
        }

    @Test
    fun `getAvailablePaymentProviders maps UNAVAILABLE fallback status to ApiException`() =
        runBlocking {
            val service = FakePaymentService(
                onGetAvailablePaymentProviders = {
                    throw GrpcStatus.UNAVAILABLE
                        .withDescription("payment service unavailable")
                        .asException()
                },
            )
            val harness = createHarness(service)

            val result = harness.dataSource.getAvailablePaymentProviders()

            val exception = result.exceptionOrNull() as ApiException
            assertEquals("UNAVAILABLE", exception.code)
            assertEquals("payment service unavailable", exception.message)
            assertEquals(1, service.getAvailablePaymentProvidersCallCount)
        }

    // ---------- Cancellation ----------

    @Test
    fun `createBinding rethrows CancellationException when coroutine is cancelled`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val service = FakePaymentService(
            onCreateBinding = {
                started.complete(Unit)
                gate.await()
                createBindingResponse {
                    customerId = "cus_123"
                    clientSecret = "pi_secret_123"
                    ephemeralKeySecret = "ek_secret_123"
                }
            },
        )
        val harness = createHarness(service)

        val deferred = async {
            harness.dataSource.createBinding()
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

    private fun createHarness(
        service: FakePaymentService,
        tokenProvider: FakeTokenProvider = FakeTokenProvider(
            initialToken = "valid-token",
            refreshResult = "fresh-token",
        ),
    ): TestHarness {
        val receivedAuthHeaders = Collections.synchronizedList(mutableListOf<String?>())
        val authCaptureInterceptor = object : ServerInterceptor {
            override fun <ReqT, RespT> interceptCall(
                call: ServerCall<ReqT, RespT>,
                headers: Metadata,
                next: ServerCallHandler<ReqT, RespT>,
            ): ServerCall.Listener<ReqT> {
                receivedAuthHeaders.add(headers.get(authorizationKey))
                return next.startCall(call, headers)
            }
        }
        val serverName = InProcessServerBuilder.generateName()
        val server = grpcCleanup.register(
            InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(service)
                .intercept(authCaptureInterceptor)
                .build()
                .start(),
        )
        val channel = grpcCleanup.register(
            InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .intercept(GrpcAuthInterceptor(tokenProvider))
                .build(),
        )
        checkNotNull(server)
        val stub = PaymentServiceGrpcKt.PaymentServiceCoroutineStub(channel)
        val ioDispatcher = ImmediateDispatcher()
        val coordinator = TokenRefreshCoordinator(tokenProvider, ioDispatcher)
        return TestHarness(
            dataSource = GrpcPaymentRemoteDataSourceImpl(stub, coordinator, ioDispatcher),
            receivedAuthHeaders = receivedAuthHeaders,
        )
    }

    private data class TestHarness(
        val dataSource: GrpcPaymentRemoteDataSourceImpl,
        val receivedAuthHeaders: List<String?>,
    )

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }

    private class FakeTokenProvider(
        initialToken: String?,
        private val refreshResult: String?,
    ) : TokenProvider {

        @Volatile
        private var currentToken: String? = initialToken

        var refreshCallCount: Int = 0
            private set

        var lastRefreshTransport: AuthTransport? = null
            private set

        var clearCallCount: Int = 0
            private set

        override fun getAccessToken(): String? = currentToken

        override fun refreshToken(transport: AuthTransport): String? {
            refreshCallCount++
            lastRefreshTransport = transport
            currentToken = refreshResult
            return refreshResult
        }

        override fun clearTokens() {
            clearCallCount++
            currentToken = null
        }
    }

    private class FakePaymentService(
        private val onCreateBinding: suspend (CreateBindingRequest) -> CreateBindingResponse = {
            error("Unexpected createBinding call")
        },
        private val onGetAvailablePaymentProviders:
        suspend (GetAvailablePaymentProvidersRequest) -> GetAvailablePaymentProvidersResponse = {
            error("Unexpected getAvailablePaymentProviders call")
        },
    ) : PaymentServiceGrpcKt.PaymentServiceCoroutineImplBase() {

        var createBindingCallCount: Int = 0
            private set

        var lastCreateBindingRequest: CreateBindingRequest? = null
            private set

        var getAvailablePaymentProvidersCallCount: Int = 0
            private set

        override suspend fun createBinding(request: CreateBindingRequest): CreateBindingResponse {
            createBindingCallCount++
            lastCreateBindingRequest = request
            return onCreateBinding(request)
        }

        override suspend fun getAvailablePaymentProviders(
            request: GetAvailablePaymentProvidersRequest,
        ): GetAvailablePaymentProvidersResponse {
            getAvailablePaymentProvidersCallCount++
            return onGetAvailablePaymentProviders(request)
        }
    }
}
