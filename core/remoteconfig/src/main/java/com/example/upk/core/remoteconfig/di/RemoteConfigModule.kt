package com.example.upk.core.remoteconfig.di

import com.example.upk.core.remoteconfig.RemoteConfigProvider
import com.example.upk.core.remoteconfig.firebase.FirebaseRemoteConfigClient
import com.example.upk.core.remoteconfig.firebase.FirebaseRemoteConfigProvider
import com.example.upk.core.remoteconfig.firebase.RemoteConfigClient
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RemoteConfigModule {

    @Binds
    @Singleton
    abstract fun bindRemoteConfigClient(
        implementation: FirebaseRemoteConfigClient,
    ): RemoteConfigClient

    @Binds
    @Singleton
    abstract fun bindRemoteConfigProvider(
        implementation: FirebaseRemoteConfigProvider,
    ): RemoteConfigProvider
}
