package com.example.upk.appicon.data.di

import com.example.upk.appicon.data.repository.AppIconConfigRepositoryImpl
import com.example.upk.appicon.domain.repository.AppIconConfigRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AppIconDataModule {

    @Binds
    @Singleton
    abstract fun bindAppIconConfigRepository(
        implementation: AppIconConfigRepositoryImpl,
    ): AppIconConfigRepository
}
