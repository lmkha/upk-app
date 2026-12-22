package com.example.upk.payment.data.repository

import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.data.remote.PaymentRemoteDataSource

class FakePaymentRemoteDataSource(
    var createBindingResult: Result<CreatePaymentBindingDto> = Result.failure(
        IllegalStateException("createBindingResult not configured"),
    ),
    var providersResult: Result<List<PaymentProviderDto>> = Result.failure(
        IllegalStateException("providersResult not configured"),
    ),
) : PaymentRemoteDataSource {

    var createBindingCallCount: Int = 0
        private set

    var getAvailablePaymentProvidersCallCount: Int = 0
        private set

    override suspend fun createBinding(): Result<CreatePaymentBindingDto> {
        createBindingCallCount++
        return createBindingResult
    }

    override suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderDto>> {
        getAvailablePaymentProvidersCallCount++
        return providersResult
    }
}
