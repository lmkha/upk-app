package com.example.upk.appicon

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
            ComponentState.ENABLED -> true
            ComponentState.DEFAULT -> variant == AppIconVariant.DEFAULT
            ComponentState.DISABLED -> false
        }

    internal companion object {
        const val ALIAS_DEFAULT = "com.example.upk.MainActivityDefault"
        const val ALIAS_CHRISTMAS = "com.example.upk.MainActivityChristmas"
        const val ALIAS_LUNAR_NEW_YEAR = "com.example.upk.MainActivityLunarNewYear"
        const val ALIAS_LUNAR_NEW_YEAR_ALT = "com.example.upk.MainActivityLunarNewYearAlt"

        fun AppIconVariant.aliasClassName(): String = when (this) {
            AppIconVariant.DEFAULT -> ALIAS_DEFAULT
            AppIconVariant.CHRISTMAS -> ALIAS_CHRISTMAS
            AppIconVariant.LUNAR_NEW_YEAR -> ALIAS_LUNAR_NEW_YEAR
            AppIconVariant.LUNAR_NEW_YEAR_ALT -> ALIAS_LUNAR_NEW_YEAR_ALT
        }
    }
}
