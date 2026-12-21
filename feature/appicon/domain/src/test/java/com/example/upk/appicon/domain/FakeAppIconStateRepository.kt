package com.example.upk.appicon.domain

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

internal class FakeAppIconStateRepository : AppIconStateRepository {

    val currentIcon = MutableStateFlow(AppIconVariant.DEFAULT)

    var observeError: Throwable? = null

    var observeCallCount: Int = 0
        private set

    override fun observeCurrentIcon(): Flow<AppIconVariant> {
        observeCallCount += 1
        val error = observeError
        return if (error != null) {
            flow { throw error }
        } else {
            currentIcon
        }
    }
}
