package com.example.upk.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

internal interface ComponentStateGateway {
    fun getComponentEnabledSetting(className: String): Int

    fun setComponentEnabled(className: String, enabled: Boolean)
}

@Singleton
internal class PackageManagerComponentStateGateway @Inject constructor(
    @ApplicationContext private val context: Context,
) : ComponentStateGateway {

    private val packageManager: PackageManager = context.packageManager

    override fun getComponentEnabledSetting(className: String): Int =
        packageManager.getComponentEnabledSetting(
            ComponentName(context.packageName, className),
        )

    override fun setComponentEnabled(className: String, enabled: Boolean) {
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, className),
            state,
            PackageManager.DONT_KILL_APP,
        )
    }
}
