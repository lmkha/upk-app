package com.example.upk.tutorial.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore
import com.example.upk.core.domain.tutorial.TutorialFlowController
import com.example.upk.tutorial.data.TutorialPreferences
import com.example.upk.tutorial.data.local.datasource.TutorialLocalDataSource
import com.example.upk.tutorial.data.local.datasource.TutorialLocalDataSourceImpl
import com.example.upk.tutorial.data.local.datastore.TutorialPreferencesSerializer
import com.example.upk.tutorial.data.repository.TutorialFlowSessionManagerImpl
import com.example.upk.tutorial.data.repository.TutorialRepositoryImpl
import com.example.upk.tutorial.domain.repository.TutorialFlowSessionManager
import com.example.upk.tutorial.domain.repository.TutorialRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TutorialDataModule {

    @Binds
    @Singleton
    abstract fun bindTutorialRepository(
        impl: TutorialRepositoryImpl,
    ): TutorialRepository

    @Binds
    @Singleton
    abstract fun bindTutorialLocalDataSource(
        impl: TutorialLocalDataSourceImpl,
    ): TutorialLocalDataSource

    @Binds
    @Singleton
    abstract fun bindTutorialFlowSessionManager(
        impl: TutorialFlowSessionManagerImpl,
    ): TutorialFlowSessionManager

    @Binds
    @Singleton
    abstract fun bindTutorialFlowController(
        impl: TutorialFlowSessionManagerImpl,
    ): TutorialFlowController

    companion object {
        @Provides
        @Singleton
        fun provideTutorialPreferences(
            @ApplicationContext context: Context,
        ): DataStore<TutorialPreferences> {
            return context.tutorialPreferences
        }
    }
}

private val Context.tutorialPreferences: DataStore<TutorialPreferences> by dataStore(
    fileName = "tutorial_preferences.pb",
    serializer = TutorialPreferencesSerializer,
)
