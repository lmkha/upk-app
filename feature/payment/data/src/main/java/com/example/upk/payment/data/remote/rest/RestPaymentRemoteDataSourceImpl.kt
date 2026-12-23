package com.example.upk.payment.data.remote.rest

import com.example.upk.core.common.IoDispatcher
import com.example.upk.core.data.remote.rest.RestRemoteDataSource
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.data.remote.PaymentRemoteDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RestPaymentRemoteDataSourceImpl @Inject constructor(
    private val paymentApi: PaymentApi,
    json: Json,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : RestRemoteDataSource(json, ioDispatcher), PaymentRemoteDataSource {

    override suspend fun createBinding(): Result<CreatePaymentBindingDto> {
        return execute { paymentApi.createBinding(CreateBindingRequest()) }
    }

    override suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderDto>> {
        return execute { paymentApi.getAvailablePaymentProviders() }
    }
}
