package com.example.upk.core.data.remote.rest

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RestApiClientModule {

    @Binds
    @Singleton
    abstract fun bindRestApiClient(
        impl: RestApiClientImpl,
    ): RestApiClient
}
