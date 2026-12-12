package com.example.upk.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface Destination {

    /** Navigation graph container that groups child destinations and does not emit screen analytics. */
    @Serializable
    sealed interface Graph : Destination

    /** Leaf screen destination that must be mapped to an analytics screen name. */
    @Serializable
    sealed interface Screen : Destination

    @Serializable
    data object MainGraph : Graph {
        @Serializable
        data object Home : Screen
    }

    @Serializable
    data object SettingsGraph : Graph {
        @Serializable
        data object Settings : Screen

        @Serializable
        data object AppearanceTutorialGraph : Graph {
            @Serializable
            data object SettingsStep : Screen

            @Serializable
            data object HomeStep : Screen
        }
    }
}
