package com.example.upk.appicon

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconConfigRepository
import kotlinx.coroutines.CompletableDeferred

internal class FakeAppIconConfigRepository : AppIconConfigRepository {

    var desiredIcon: AppIconVariant = AppIconVariant.DEFAULT
    var refreshError: Throwable? = null
    var refreshGate: CompletableDeferred<Unit>? = null

    var refreshCallCount: Int = 0
        private set

    override suspend fun refreshAndGetDesiredIcon(): AppIconVariant {
        refreshCallCount += 1
        refreshGate?.await()
        refreshError?.let { throw it }
        return desiredIcon
    }
}
