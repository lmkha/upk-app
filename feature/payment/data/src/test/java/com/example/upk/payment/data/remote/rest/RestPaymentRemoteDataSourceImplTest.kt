package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.CoreCommonModule
import com.example.upk.core.common.network.ApiException
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import kotlin.coroutines.CoroutineContext

class RestPaymentRemoteDataSourceImplTest {

    private val jsonType = "application/json".toMediaType()

    // ---------- createBinding ----------

    @Test
    fun `createBinding sends default payload and decodes success envelope`() = runBlocking {
        val fakeApi = FakePaymentApi(
            createBindingResponse = ok(
                """{"data":{"customerId":"cus_123","clientSecret":"pi_secret_123","ephemeralKeySecret":"ek_secret_123"},"message":"ok"}""",
            ),
        )
        val dataSource = RestPaymentRemoteDataSourceImpl(
            paymentApi = fakeApi,
            json = CoreCommonModule.provideJson(),
            ioDispatcher = ImmediateDispatcher(),
        )

        val result = dataSource.createBinding()

        assertEquals(
            CreatePaymentBindingDto(
                customerId = "cus_123",
                clientSecret = "pi_secret_123",
                ephemeralKeySecret = "ek_secret_123",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, fakeApi.createBindingCallCount)
        assertEquals(CreateBindingRequest(), fakeApi.lastCreateBindingRequest)
    }

    @Test
    fun `createBinding maps HTTP error envelope to ApiException`() = runBlocking {
        val fakeApi = FakePaymentApi(
            createBindingResponse = Response.error(
                400,
                """{"message":"Invalid payment request","code":"INVALID_PAYMENT"}""".toResponseBody(jsonType),
            ),
        )
        val dataSource = RestPaymentRemoteDataSourceImpl(
            paymentApi = fakeApi,
            json = CoreCommonModule.provideJson(),
            ioDispatcher = ImmediateDispatcher(),
        )

        val result = dataSource.createBinding()

        val exception = result.exceptionOrNull() as ApiException
        assertEquals("INVALID_PAYMENT", exception.code)
        assertEquals("Invalid payment request", exception.message)
        assertEquals(1, fakeApi.createBindingCallCount)
    }

    // ---------- getAvailablePaymentProviders ----------

    @Test
    fun `getAvailablePaymentProviders decodes provider list from success envelope`() = runBlocking {
        val fakeApi = FakePaymentApi(
            providersResponse = ok(
                """{"data":[{"id":"prov_1","name":"Stripe","code":"STRIPE","logo":"https://example.com/stripe.png","priority":1,"isDefault":true,"description":"Card","status":"ACTIVE"}],"message":"ok"}""",
            ),
        )
        val dataSource = RestPaymentRemoteDataSourceImpl(
            paymentApi = fakeApi,
            json = CoreCommonModule.provideJson(),
            ioDispatcher = ImmediateDispatcher(),
        )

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
                    description = "Card",
                    status = "ACTIVE",
                ),
            ),
            result.getOrThrow(),
        )
        assertEquals(1, fakeApi.getAvailablePaymentProvidersCallCount)
    }

    private fun ok(body: String): Response<ResponseBody> {
        val rawResponse = okhttp3.Response.Builder()
            .request(Request.Builder().url("http://localhost/test").build())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .build()
        return Response.success(body.toResponseBody(jsonType), rawResponse)
    }

    private class FakePaymentApi(
        private val createBindingResponse: Response<ResponseBody>? = null,
        private val providersResponse: Response<ResponseBody>? = null,
    ) : PaymentApi {

        var createBindingCallCount: Int = 0
            private set

        var lastCreateBindingRequest: CreateBindingRequest? = null
            private set

        var getAvailablePaymentProvidersCallCount: Int = 0
            private set

        override suspend fun createBinding(request: CreateBindingRequest): Response<ResponseBody> {
            createBindingCallCount++
            lastCreateBindingRequest = request
            return checkNotNull(createBindingResponse) { "Unexpected createBinding call" }
        }

        override suspend fun getAvailablePaymentProviders(): Response<ResponseBody> {
            getAvailablePaymentProvidersCallCount++
            return checkNotNull(providersResponse) {
                "Unexpected getAvailablePaymentProviders call"
            }
        }
    }

    private class ImmediateDispatcher : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            block.run()
        }
    }
}
