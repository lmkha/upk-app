package com.example.upk.auth.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore
import com.example.upk.auth.data.AuthPreferences
import com.example.upk.auth.data.local.datasource.AuthLocalDataSource
import com.example.upk.auth.data.local.datasource.AuthLocalDataSourceImpl
import com.example.upk.auth.data.local.datastore.AuthPreferencesSerializer
import com.example.upk.auth.data.remote.grpc.GrpcAuthRemoteDataSourceImpl
import com.example.upk.auth.data.remote.rest.AuthApi
import com.example.upk.auth.data.remote.rest.RestAuthRemoteDataSourceImpl
import com.example.upk.auth.data.token.TokenRefresherImpl
import com.example.upk.auth.data.token.TokenStoreImpl
import com.example.upk.core.data.remote.GrpcTokenRefresher
import com.example.upk.core.data.remote.RestTokenRefresher
import com.example.upk.core.data.remote.TokenRefresher
import com.example.upk.core.data.remote.TokenStore
import com.example.upk.core.data.remote.grpc.UnauthenticatedGrpcClient
import com.example.upk.core.data.remote.grpc.UnauthenticatedGrpcClientFactory
import com.example.upk.core.data.remote.rest.RestClient
import com.example.upk.core.data.remote.rest.RestClientFactory
import com.example.upk.core.data.remote.rest.UnauthenticatedRetrofit
import com.example.upk.core.grpcproto.auth.v1.AuthServiceGrpcKt
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.grpc.ManagedChannel
import retrofit2.Retrofit
import javax.inject.Singleton

private val Context.authPreferences: DataStore<AuthPreferences> by dataStore(
    fileName = "auth_preferences.pb",
    serializer = AuthPreferencesSerializer,
)

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    @Singleton
    abstract fun bindTokenStore(
        impl: TokenStoreImpl,
    ): TokenStore

    @Binds
    abstract fun bindAuthLocalDataSource(
        impl: AuthLocalDataSourceImpl,
    ): AuthLocalDataSource

    companion object {
        @Provides
        @Singleton
        @RestTokenRefresher
        fun provideRestTokenRefresher(
            restAuthRemoteDataSource: RestAuthRemoteDataSourceImpl,
        ): TokenRefresher {
            return TokenRefresherImpl(restAuthRemoteDataSource)
        }

        @Provides
        @Singleton
        @GrpcTokenRefresher
        fun provideGrpcTokenRefresher(
            grpcAuthRemoteDataSource: GrpcAuthRemoteDataSourceImpl,
        ): TokenRefresher {
            return TokenRefresherImpl(grpcAuthRemoteDataSource)
        }

        @Provides
        @Singleton
        fun provideAuthRestClient(
            @UnauthenticatedRetrofit retrofit: Retrofit,
            factory: RestClientFactory,
        ): RestClient<AuthApi> {
            return factory.create(retrofit, AuthApi::class.java)
        }

        @Provides
        @Singleton
        fun provideAuthGrpcClient(
            channel: ManagedChannel,
            factory: UnauthenticatedGrpcClientFactory,
        ): UnauthenticatedGrpcClient<AuthServiceGrpcKt.AuthServiceCoroutineStub> {
            return factory.create(AuthServiceGrpcKt.AuthServiceCoroutineStub(channel))
        }

        @Provides
        @Singleton
        fun provideAuthPreferences(
            @ApplicationContext context: Context,
        ): DataStore<AuthPreferences> {
            return context.authPreferences
        }
    }
}
