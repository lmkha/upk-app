package com.example.upk.payment.data.remote.rest

import com.example.upk.core.data.remote.rest.RestApiClient
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.data.remote.PaymentRemoteDataSource
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RestPaymentRemoteDataSourceImpl @Inject constructor(
    private val paymentApi: PaymentApi,
    private val restApiClient: RestApiClient,
) : PaymentRemoteDataSource {

    override suspend fun createBinding(): Result<CreatePaymentBindingDto> {
        return restApiClient.execute { paymentApi.createBinding(CreateBindingRequest()) }
    }

    override suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderDto>> {
        return restApiClient.execute { paymentApi.getAvailablePaymentProviders() }
    }
}
