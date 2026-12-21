package com.example.upk.appicon.domain

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconConfigRepository

internal class FakeAppIconConfigRepository : AppIconConfigRepository {

    var desiredIcon: AppIconVariant = AppIconVariant.DEFAULT
    var refreshError: Throwable? = null

    var refreshCallCount: Int = 0
        private set

    override suspend fun refreshAndGetDesiredIcon(): AppIconVariant {
        refreshCallCount += 1
        refreshError?.let { throw it }
        return desiredIcon
    }
}
