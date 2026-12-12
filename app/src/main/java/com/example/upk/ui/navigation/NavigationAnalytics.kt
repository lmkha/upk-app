package com.example.upk.ui.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import kotlin.reflect.KClass

internal val RegisteredAnalyticsScreens: List<Destination.Screen> = listOf(
    Destination.MainGraph.Home,
    Destination.SettingsGraph.Settings,
    Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
    Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
)

internal fun Destination.toAnalyticsScreenName(): String? = when (this) {
    is Destination.Graph -> null
    is Destination.Screen -> toAnalyticsScreenName()
}

internal fun Destination.Screen.toAnalyticsScreenName(): String = when (this) {
    Destination.MainGraph.Home -> "home"
    Destination.SettingsGraph.Settings -> "setting"
    Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep -> "setting_appearance_tutorial"
    Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep -> "setting_appearance_home_tutorial"
}

internal fun resolveAnalyticsScreenName(
    matchesRoute: (KClass<out Destination.Screen>) -> Boolean,
): String? = RegisteredAnalyticsScreens
    .firstOrNull { screen -> matchesRoute(screen::class) }
    ?.toAnalyticsScreenName()

internal fun NavDestination.toAnalyticsScreenName(): String? =
    resolveAnalyticsScreenName { routeClass -> hasRoute(routeClass) }
