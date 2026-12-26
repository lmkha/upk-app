package com.example.upk.payment.data.remote.grpc

import com.example.upk.core.common.network.ApiException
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
import io.grpc.inprocess.InProcessChannelBuilder
import io.grpc.inprocess.InProcessServerBuilder
import io.grpc.testing.GrpcCleanupRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GrpcPaymentRemoteDataSourceImplTest {

    @get:Rule
    val grpcCleanup: GrpcCleanupRule = GrpcCleanupRule()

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
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
        val publicClient = FakeUnauthenticatedGrpcClient(stub)
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.createBinding()

        assertEquals(
            CreatePaymentBindingDto(
                customerId = "cus_123",
                clientSecret = "pi_secret_123",
                ephemeralKeySecret = "ek_secret_123",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, authenticatedClient.executeCallCount)
        assertEquals(0, publicClient.executeCallCount)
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
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
        val publicClient = FakeUnauthenticatedGrpcClient(stub)
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.createBinding()

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, authenticatedClient.executeCallCount)
        assertEquals(0, publicClient.executeCallCount)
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
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
        val publicClient = FakeUnauthenticatedGrpcClient(stub)
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.createBinding()

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, authenticatedClient.executeCallCount)
        assertEquals(0, publicClient.executeCallCount)
        assertEquals(1, service.createBindingCallCount)
    }

    @Test
    fun `createBinding fails when response has blank ephemeral key secret`() = runBlocking {
        val service = FakePaymentService(
            onCreateBinding = {
                createBindingResponse {
                    customerId = "cus_123"
                    clientSecret = "pi_secret_123"
                    ephemeralKeySecret = "   "
                }
            },
        )
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
        val publicClient = FakeUnauthenticatedGrpcClient(stub)
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.createBinding()

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, authenticatedClient.executeCallCount)
        assertEquals(0, publicClient.executeCallCount)
        assertEquals(1, service.createBindingCallCount)
    }

    @Test
    fun `createBinding propagates failure from AuthenticatedGrpcClient`() = runBlocking {
        val expectedError = ApiException(
            code = "PAYMENT_BINDING_INVALID",
            message = "Binding request is invalid",
        )
        val service = FakePaymentService(
            onCreateBinding = {
                createBindingResponse {
                    customerId = "unused"
                    clientSecret = "unused"
                    ephemeralKeySecret = "unused"
                }
            },
        )
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub).apply {
            executeError = expectedError
        }
        val publicClient = FakeUnauthenticatedGrpcClient(stub)
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.createBinding()

        assertSame(expectedError, result.exceptionOrNull())
        assertEquals(1, authenticatedClient.executeCallCount)
        assertEquals(0, publicClient.executeCallCount)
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
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
        val publicClient = FakeUnauthenticatedGrpcClient(stub)
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.getAvailablePaymentProviders()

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
        assertEquals(0, authenticatedClient.executeCallCount)
        assertEquals(1, publicClient.executeCallCount)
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
            val stub = createStub(service)
            val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
            val publicClient = FakeUnauthenticatedGrpcClient(stub)
            val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

            val result = dataSource.getAvailablePaymentProviders()

            assertEquals(emptyList<PaymentProviderDto>(), result.getOrThrow())
            assertEquals(0, authenticatedClient.executeCallCount)
            assertEquals(1, publicClient.executeCallCount)
            assertEquals(1, service.getAvailablePaymentProvidersCallCount)
        }

    @Test
    fun `getAvailablePaymentProviders propagates failure from UnauthenticatedGrpcClient`() = runBlocking {
        val expectedError = ApiException(
            code = "PROVIDERS_UNAVAILABLE",
            message = "Unable to load payment providers",
        )
        val service = FakePaymentService(
            onGetAvailablePaymentProviders = {
                getAvailablePaymentProvidersResponse {}
            },
        )
        val stub = createStub(service)
        val authenticatedClient = FakeAuthenticatedGrpcClient(stub)
        val publicClient = FakeUnauthenticatedGrpcClient(stub).apply {
            executeError = expectedError
        }
        val dataSource = GrpcPaymentRemoteDataSourceImpl(authenticatedClient, publicClient)

        val result = dataSource.getAvailablePaymentProviders()

        assertSame(expectedError, result.exceptionOrNull())
        assertEquals(0, authenticatedClient.executeCallCount)
        assertEquals(1, publicClient.executeCallCount)
        assertEquals(1, service.getAvailablePaymentProvidersCallCount)
    }

    private fun createStub(
        service: FakePaymentService,
    ): PaymentServiceGrpcKt.PaymentServiceCoroutineStub {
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
        return PaymentServiceGrpcKt.PaymentServiceCoroutineStub(channel)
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
