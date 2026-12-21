package com.example.upk.appicon.domain

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconSwitcher

internal class FakeAppIconSwitcher : AppIconSwitcher {

    var currentIcon: AppIconVariant = AppIconVariant.DEFAULT

    var setActiveIconCallCount: Int = 0
        private set

    var lastRequestedVariant: AppIconVariant? = null
        private set

    override fun getActiveIcon(): AppIconVariant = currentIcon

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
