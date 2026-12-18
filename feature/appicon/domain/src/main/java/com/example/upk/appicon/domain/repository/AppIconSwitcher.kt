package com.example.upk.appicon.domain.repository

import com.example.upk.appicon.domain.models.AppIconVariant

interface AppIconSwitcher {
    fun getActiveIcon(): AppIconVariant

    /**
     * Switches the active launcher icon to [variant].
     * Returns true when component state changed, false when [variant] was already active.
     */
    fun setActiveIcon(variant: AppIconVariant): Boolean
}
