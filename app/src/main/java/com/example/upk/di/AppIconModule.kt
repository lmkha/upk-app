package com.example.upk.di

import com.example.upk.appicon.AppIconSyncCoordinator
import com.example.upk.appicon.ComponentStateGateway
import com.example.upk.appicon.PackageManagerAppIconSwitcher
import com.example.upk.appicon.PackageManagerComponentStateGateway
import com.example.upk.appicon.domain.repository.AppIconStateRepository
import com.example.upk.appicon.domain.repository.AppIconSwitcher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AppIconModule {

    @Binds
    @Singleton
    abstract fun bindComponentStateGateway(
        implementation: PackageManagerComponentStateGateway,
    ): ComponentStateGateway

    @Binds
    @Singleton
    abstract fun bindAppIconSwitcher(
        implementation: PackageManagerAppIconSwitcher,
    ): AppIconSwitcher

    @Binds
    @Singleton
    abstract fun bindAppIconStateRepository(
        implementation: AppIconSyncCoordinator,
    ): AppIconStateRepository
}
