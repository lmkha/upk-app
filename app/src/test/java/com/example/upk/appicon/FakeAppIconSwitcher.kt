package com.example.upk.appicon

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconSwitcher

internal class FakeAppIconSwitcher : AppIconSwitcher {

    var currentIcon: AppIconVariant = AppIconVariant.DEFAULT
    var getActiveIconError: Throwable? = null
    var setActiveIconError: Throwable? = null

    var setActiveIconCallCount: Int = 0
        private set

    var lastRequestedVariant: AppIconVariant? = null
        private set

    override fun getActiveIcon(): AppIconVariant {
        getActiveIconError?.let { throw it }
        return currentIcon
    }

    override fun setActiveIcon(variant: AppIconVariant): Boolean {
        setActiveIconCallCount += 1
        lastRequestedVariant = variant
        setActiveIconError?.let { throw it }
        if (currentIcon == variant) {
            return false
        }
        currentIcon = variant
        return true
    }
}
