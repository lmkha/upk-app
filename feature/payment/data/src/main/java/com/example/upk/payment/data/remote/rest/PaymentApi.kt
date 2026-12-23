package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface PaymentApi {
    companion object {
        const val BASE_PATH = "dev/payment/api/Payment"
    }

    @POST("$BASE_PATH/create/binding")
    suspend fun createBinding(
        @Body request: CreateBindingRequest,
    ): Response<ApiResponseBody.Success<CreatePaymentBindingDto>>

    @GET("$BASE_PATH/providers/available")
    suspend fun getAvailablePaymentProviders(): Response<ApiResponseBody.Success<List<PaymentProviderDto>>>
}
