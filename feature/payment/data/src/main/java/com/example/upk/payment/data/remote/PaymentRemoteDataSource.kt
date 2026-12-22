package com.example.upk.payment.data.remote

interface PaymentRemoteDataSource {
    suspend fun createBinding(): Result<CreatePaymentBindingDto>
    suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderDto>>
}
