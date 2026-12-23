package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.network.ApiResponseBody
import com.example.upk.payment.data.remote.PaymentProviderDto
import retrofit2.Response
import retrofit2.http.GET

interface PublicPaymentApi {
    @GET("${PaymentApi.BASE_PATH}/providers/available")
    suspend fun getAvailablePaymentProviders(): Response<ApiResponseBody.Success<List<PaymentProviderDto>>>
}
