package com.example.upk.payment.data.repository

import com.example.upk.core.data.repository.BaseRepository
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.data.remote.PaymentRemoteDataSource
import com.example.upk.payment.domain.models.CreatePaymentBindingModel
import com.example.upk.payment.domain.models.PaymentProviderModel
import com.example.upk.payment.domain.repository.PaymentRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PaymentRepositoryImpl @Inject constructor(
    private val paymentRemoteDataSource: PaymentRemoteDataSource,
) : BaseRepository(), PaymentRepository {

    override suspend fun createBinding(): Result<CreatePaymentBindingModel> {
        return paymentRemoteDataSource.createBinding().map(::mapToDomainBinding)
    }

    override suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderModel>> {
        return paymentRemoteDataSource.getAvailablePaymentProviders().map { list ->
            list.map(::mapToDomainProvider)
        }
    }

    private fun mapToDomainBinding(dto: CreatePaymentBindingDto): CreatePaymentBindingModel {
        return CreatePaymentBindingModel(
            customerId = dto.customerId,
            clientSecret = dto.clientSecret,
            ephemeralKeySecret = dto.ephemeralKeySecret,
        )
    }

    private fun mapToDomainProvider(dto: PaymentProviderDto): PaymentProviderModel {
        return PaymentProviderModel(
            id = dto.id,
            name = dto.name,
            code = dto.code,
            logo = dto.logo,
            priority = dto.priority,
            isDefault = dto.isDefault,
            description = dto.description,
            status = dto.status,
        )
    }
}
