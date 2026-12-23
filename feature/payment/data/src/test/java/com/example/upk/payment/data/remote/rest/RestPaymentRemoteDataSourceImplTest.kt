package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import retrofit2.Response

class RestPaymentRemoteDataSourceImplTest {

    // ---------- createBinding ----------

    @Test
    fun `createBinding sends default payload and returns unwrapped dto`() = runBlocking {
        val expectedDto = CreatePaymentBindingDto(
            customerId = "cus_123",
            clientSecret = "pi_secret_123",
            ephemeralKeySecret = "ek_secret_123",
        )
        val fakeApi = FakePaymentApi(
            createBindingResponse = Response.success(
                ApiResponseBody.Success(data = expectedDto, message = "ok"),
            ),
        )
        val fakeClient = FakeRestServiceClient<PaymentApi>(fakeApi)
        val dataSource = RestPaymentRemoteDataSourceImpl(fakeClient)

        val result = dataSource.createBinding()

        assertEquals(expectedDto, result.getOrThrow())
        assertEquals(1, fakeClient.authenticatedExecuteCallCount)
        assertEquals(0, fakeClient.unauthenticatedExecuteCallCount)
        assertEquals(1, fakeApi.createBindingCallCount)
        assertEquals(CreateBindingRequest(), fakeApi.lastCreateBindingRequest)
    }

    @Test
    fun `createBinding propagates failure from RestServiceClient`() = runBlocking {
        val expectedError = ApiException(
            code = "INVALID_PAYMENT",
            message = "Invalid payment request",
        )
        val fakeApi = FakePaymentApi(
            createBindingResponse = Response.success(
                ApiResponseBody.Success(
                    data = CreatePaymentBindingDto(
                        customerId = "unused",
                        clientSecret = "unused",
                        ephemeralKeySecret = "unused",
                    ),
                ),
            ),
        )
        val fakeClient = FakeRestServiceClient<PaymentApi>(fakeApi).apply {
            executeError = expectedError
        }
        val dataSource = RestPaymentRemoteDataSourceImpl(fakeClient)

        val result = dataSource.createBinding()

        assertSame(expectedError, result.exceptionOrNull())
        assertEquals(1, fakeClient.authenticatedExecuteCallCount)
        assertEquals(0, fakeClient.unauthenticatedExecuteCallCount)
        assertEquals(1, fakeApi.createBindingCallCount)
        assertEquals(CreateBindingRequest(), fakeApi.lastCreateBindingRequest)
    }

    // ---------- getAvailablePaymentProviders ----------

    @Test
    fun `getAvailablePaymentProviders returns unwrapped provider list`() = runBlocking {
        val expectedProviders = listOf(
            PaymentProviderDto(
                id = "prov_1",
                name = "Stripe",
                code = "STRIPE",
                logo = "https://example.com/stripe.png",
                priority = 1,
                isDefault = true,
                description = "Card",
                status = "ACTIVE",
            ),
        )
        val fakeApi = FakePaymentApi(
            providersResponse = Response.success(
                ApiResponseBody.Success(data = expectedProviders, message = "ok"),
            ),
        )
        val fakeClient = FakeRestServiceClient<PaymentApi>(fakeApi)
        val dataSource = RestPaymentRemoteDataSourceImpl(fakeClient)

        val result = dataSource.getAvailablePaymentProviders()

        assertEquals(expectedProviders, result.getOrThrow())
        assertEquals(0, fakeClient.authenticatedExecuteCallCount)
        assertEquals(1, fakeClient.unauthenticatedExecuteCallCount)
        assertEquals(1, fakeApi.getAvailablePaymentProvidersCallCount)
    }

    @Test
    fun `getAvailablePaymentProviders propagates failure from RestServiceClient`() = runBlocking {
        val expectedError = ApiException(
            code = "PROVIDERS_UNAVAILABLE",
            message = "Unable to load payment providers",
        )
        val fakeApi = FakePaymentApi(
            providersResponse = Response.success(
                ApiResponseBody.Success(data = emptyList()),
            ),
        )
        val fakeClient = FakeRestServiceClient<PaymentApi>(fakeApi).apply {
            executeError = expectedError
        }
        val dataSource = RestPaymentRemoteDataSourceImpl(fakeClient)

        val result = dataSource.getAvailablePaymentProviders()

        assertSame(expectedError, result.exceptionOrNull())
        assertEquals(0, fakeClient.authenticatedExecuteCallCount)
        assertEquals(1, fakeClient.unauthenticatedExecuteCallCount)
        assertEquals(1, fakeApi.getAvailablePaymentProvidersCallCount)
    }

    private class FakePaymentApi(
        private val createBindingResponse: Response<ApiResponseBody.Success<CreatePaymentBindingDto>>? = null,
        private val providersResponse: Response<ApiResponseBody.Success<List<PaymentProviderDto>>>? = null,
    ) : PaymentApi {

        var createBindingCallCount: Int = 0
            private set

        var lastCreateBindingRequest: CreateBindingRequest? = null
            private set

        var getAvailablePaymentProvidersCallCount: Int = 0
            private set

        override suspend fun createBinding(
            request: CreateBindingRequest,
        ): Response<ApiResponseBody.Success<CreatePaymentBindingDto>> {
            createBindingCallCount++
            lastCreateBindingRequest = request
            return checkNotNull(createBindingResponse) { "Unexpected createBinding call" }
        }

        override suspend fun getAvailablePaymentProviders(): Response<ApiResponseBody.Success<List<PaymentProviderDto>>> {
            getAvailablePaymentProvidersCallCount++
            return checkNotNull(providersResponse) {
                "Unexpected getAvailablePaymentProviders call"
            }
        }
    }
}
