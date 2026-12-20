package com.example.upk.appicon

import android.content.pm.PackageManager
import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconSwitcher
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class PackageManagerAppIconSwitcher @Inject constructor(
    private val componentStateGateway: ComponentStateGateway,
) : AppIconSwitcher {

    override fun getActiveIcon(): AppIconVariant =
        AppIconVariant.entries.firstOrNull(::isEffectivelyEnabled) ?: AppIconVariant.DEFAULT

    override fun setActiveIcon(variant: AppIconVariant): Boolean {
        val targetAlreadyEnabled = isEffectivelyEnabled(variant)
        val othersToDisable = AppIconVariant.entries.filter {
            it != variant && isEffectivelyEnabled(it)
        }

        if (targetAlreadyEnabled && othersToDisable.isEmpty()) {
            return false
        }

        // Enable target before disabling others so the app never loses all launcher entries.
        componentStateGateway.setComponentEnabled(variant.aliasClassName(), enabled = true)
        for (other in othersToDisable) {
            componentStateGateway.setComponentEnabled(other.aliasClassName(), enabled = false)
        }
        return true
    }

    private fun isEffectivelyEnabled(variant: AppIconVariant): Boolean =
        when (componentStateGateway.getComponentEnabledSetting(variant.aliasClassName())) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> variant == AppIconVariant.DEFAULT
            else -> false
        }

    internal companion object {
        const val ALIAS_DEFAULT = "com.example.upk.MainActivityDefault"
        const val ALIAS_CHRISTMAS = "com.example.upk.MainActivityChristmas"
        const val ALIAS_NEW_YEAR_GOAT = "com.example.upk.MainActivityNewYearGoat"
        const val ALIAS_NEW_YEAR_SHEEP = "com.example.upk.MainActivityNewYearSheep"

        fun AppIconVariant.aliasClassName(): String = when (this) {
            AppIconVariant.DEFAULT -> ALIAS_DEFAULT
            AppIconVariant.CHRISTMAS -> ALIAS_CHRISTMAS
            AppIconVariant.NEW_YEAR_GOAT -> ALIAS_NEW_YEAR_GOAT
            AppIconVariant.NEW_YEAR_SHEEP -> ALIAS_NEW_YEAR_SHEEP
        }
    }
}
