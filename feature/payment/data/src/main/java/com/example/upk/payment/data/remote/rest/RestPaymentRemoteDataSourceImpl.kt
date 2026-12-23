package com.example.upk.payment.data.remote.rest

import com.example.upk.core.data.remote.rest.RestClient
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.data.remote.PaymentRemoteDataSource
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RestPaymentRemoteDataSourceImpl @Inject constructor(
    private val paymentRestClient: RestClient<PaymentApi>,
    private val publicPaymentRestClient: RestClient<PublicPaymentApi>,
) : PaymentRemoteDataSource {

    override suspend fun createBinding(): Result<CreatePaymentBindingDto> {
        return paymentRestClient.execute { api ->
            api.createBinding(CreateBindingRequest())
        }
    }

    override suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderDto>> {
        return publicPaymentRestClient.execute { api ->
            api.getAvailablePaymentProviders()
        }
    }
}
