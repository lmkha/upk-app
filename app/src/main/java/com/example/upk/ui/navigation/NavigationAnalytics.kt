package com.example.upk.ui.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

internal fun NavDestination.toAnalyticsScreenName(): String? = when {
    hasRoute<Destination.MainGraph.Home>() -> "home"
    hasRoute<Destination.MainGraph.HomeTutorial>() -> "home_tutorial"
    hasRoute<Destination.SettingsGraph.Settings>() -> "setting"
    hasRoute<Destination.SettingsGraph.AppearanceTutorial>() -> "setting_appearance_tutorial"
    else -> null
}