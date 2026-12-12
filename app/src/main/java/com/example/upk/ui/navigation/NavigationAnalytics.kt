package com.example.upk.ui.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

internal fun NavDestination.toAnalyticsScreenName(): String? = when {
    hasRoute<Destination.MainGraph.Home>() -> "home"
    hasRoute<Destination.SettingsGraph.Settings>() -> "setting"
    hasRoute<Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep>() -> "setting_appearance_tutorial"
    hasRoute<Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep>() -> "setting_appearance_home_tutorial"
    else -> null
}
