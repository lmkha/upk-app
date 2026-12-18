package com.example.upk.appicon.data.repository

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconConfigRepository
import com.example.upk.core.remoteconfig.RemoteConfigProvider
import javax.inject.Inject
import javax.inject.Singleton

private const val KEY_APP_ICON_VARIANT = "app_icon_variant"

@Singleton
internal class AppIconConfigRepositoryImpl @Inject constructor(
    private val remoteConfigProvider: RemoteConfigProvider,
) : AppIconConfigRepository {

    override suspend fun refreshAndGetDesiredIcon(): AppIconVariant {
        remoteConfigProvider.fetchAndActivate()
        val rawValue = remoteConfigProvider.getString(
            key = KEY_APP_ICON_VARIANT,
            defaultValue = AppIconVariant.DEFAULT.remoteValue,
        )
        return AppIconVariant.fromRemoteValue(rawValue)
    }
}
