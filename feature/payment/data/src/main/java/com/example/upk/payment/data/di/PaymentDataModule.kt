package com.example.upk.payment.data.di

import com.example.upk.core.data.remote.grpc.GrpcServiceClient
import com.example.upk.core.data.remote.grpc.GrpcServiceClientFactory
import com.example.upk.core.data.remote.rest.UnauthenticatedRetrofit
import com.example.upk.core.grpcproto.payment.v1.PaymentServiceGrpcKt
import com.example.upk.payment.data.remote.PaymentRemoteDataSource
import com.example.upk.payment.data.remote.grpc.GrpcPaymentRemoteDataSourceImpl
import com.example.upk.payment.data.remote.rest.PaymentApi
import com.example.upk.payment.data.repository.PaymentRepositoryImpl
import com.example.upk.payment.domain.repository.PaymentRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.grpc.ManagedChannel
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PaymentDataModule {

    @Binds
    @Singleton
    abstract fun bindPaymentRepository(
        impl: PaymentRepositoryImpl,
    ): PaymentRepository

    // Swap parameter type to RestPaymentRemoteDataSourceImpl to fall back to REST.
    @Binds
    @Singleton
    abstract fun bindPaymentRemoteDataSource(
        impl: GrpcPaymentRemoteDataSourceImpl,
    ): PaymentRemoteDataSource

    companion object {
        @Provides
        @Singleton
        fun providePaymentApi(@UnauthenticatedRetrofit retrofit: Retrofit): PaymentApi {
            return retrofit.create(PaymentApi::class.java)
        }

        @Provides
        @Singleton
        fun providePaymentGrpcClient(
            channel: ManagedChannel,
            factory: GrpcServiceClientFactory,
        ): GrpcServiceClient<PaymentServiceGrpcKt.PaymentServiceCoroutineStub> {
            return factory.create(PaymentServiceGrpcKt.PaymentServiceCoroutineStub(channel))
        }
    }
}
