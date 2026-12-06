package com.example.upk.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface Destination {

    @Serializable
    data object MainGraph : Destination {
        @Serializable
        data object Home : Destination
    }

    @Serializable
    data object SettingsGraph : Destination {
        @Serializable
        data object Settings : Destination

        @Serializable
        data object AppearanceTutorial : Destination

        @Serializable
        data object AppearanceHomeTutorial : Destination
    }
}
