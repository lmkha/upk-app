package com.example.upk.appicon.domain

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconSwitcher

internal class FakeAppIconSwitcher : AppIconSwitcher {

    var currentIcon: AppIconVariant = AppIconVariant.DEFAULT

    var getActiveIconError: Throwable? = null

    var getActiveIconCallCount: Int = 0
        private set

    var setActiveIconCallCount: Int = 0
        private set

    var lastRequestedVariant: AppIconVariant? = null
        private set

    override fun getActiveIcon(): AppIconVariant {
        getActiveIconCallCount += 1
        getActiveIconError?.let { throw it }
        return currentIcon
    }

    override fun setActiveIcon(variant: AppIconVariant): Boolean {
        setActiveIconCallCount += 1
        lastRequestedVariant = variant
        if (currentIcon == variant) {
            return false
        }
        currentIcon = variant
        return true
    }
}
