package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface PaymentApi {
    companion object {
        const val BASE_PATH = "dev/payment/api/Payment"
    }

    @POST("$BASE_PATH/create/binding")
    suspend fun createBinding(
        @Body request: CreateBindingRequest,
    ): Response<ApiResponseBody.Success<CreatePaymentBindingDto>>
}
