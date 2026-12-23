package com.example.upk.payment.data.remote.grpc

import com.example.upk.core.data.remote.grpc.AuthenticatedGrpcApiClient
import com.example.upk.core.data.remote.grpc.GrpcApiClient
import com.example.upk.core.data.remote.grpc.UnauthenticatedGrpcApiClient
import com.example.upk.core.grpcproto.payment.v1.PaymentServiceGrpcKt
import com.example.upk.core.grpcproto.payment.v1.createBindingRequest
import com.example.upk.core.grpcproto.payment.v1.getAvailablePaymentProvidersRequest
import com.example.upk.payment.data.remote.CreateBindingDefaults
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.data.remote.PaymentRemoteDataSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * gRPC implementation of [PaymentRemoteDataSource] using the shared gRPC channel.
 *
 * Delegates Rich Error Model mapping, single-retry token refresh on `UNAUTHENTICATED`, and
 * cancellation propagation to [GrpcApiClient] qualified with [AuthenticatedGrpcApiClient].
 */
@Singleton
class GrpcPaymentRemoteDataSourceImpl @Inject constructor(
    private val paymentServiceStub: PaymentServiceGrpcKt.PaymentServiceCoroutineStub,
    @AuthenticatedGrpcApiClient private val authenticatedGrpcApiClient: GrpcApiClient,
    @UnauthenticatedGrpcApiClient private val unauthenticatedGrpcApiClient: GrpcApiClient,
) : PaymentRemoteDataSource {

    override suspend fun createBinding(): Result<CreatePaymentBindingDto> {
        return authenticatedGrpcApiClient.execute(paymentServiceStub) { stub ->
            val request = createBindingRequest {
                method = CreateBindingDefaults.METHOD
                userId = CreateBindingDefaults.USER_ID
                email = CreateBindingDefaults.EMAIL
                bindingType = CreateBindingDefaults.BINDING_TYPE
                bindingMode = CreateBindingDefaults.BINDING_MODE
                deviceType = CreateBindingDefaults.DEVICE_TYPE
                isDefault = CreateBindingDefaults.IS_DEFAULT
            }
            val response = stub.createBinding(request)
            check(
                response.customerId.isNotBlank() &&
                    response.clientSecret.isNotBlank() &&
                    response.ephemeralKeySecret.isNotBlank(),
            ) {
                "CreateBinding response contained blank required fields"
            }
            CreatePaymentBindingDto(
                customerId = response.customerId,
                clientSecret = response.clientSecret,
                ephemeralKeySecret = response.ephemeralKeySecret,
            )
        }
    }

    override suspend fun getAvailablePaymentProviders(): Result<List<PaymentProviderDto>> {
        return unauthenticatedGrpcApiClient.execute(paymentServiceStub) { stub ->
            val response = stub.getAvailablePaymentProviders(
                getAvailablePaymentProvidersRequest {},
            )
            response.providersList.map { provider ->
                PaymentProviderDto(
                    id = provider.id,
                    name = provider.name,
                    code = provider.code,
                    logo = provider.logo,
                    priority = provider.priority,
                    isDefault = provider.isDefault,
                    description = provider.description,
                    status = provider.status,
                )
            }
        }
    }
}
