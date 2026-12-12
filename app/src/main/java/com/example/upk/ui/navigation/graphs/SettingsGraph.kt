package com.example.upk.ui.navigation.graphs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.upk.settings.ui.SettingsScreen
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.navigation.graphs.tutorial.appearanceTutorialGraph

internal fun NavGraphBuilder.settingsGraph(
    navController: NavHostController,
) {
    navigation<Destination.SettingsGraph>(startDestination = Destination.SettingsGraph.Settings) {
        composable<Destination.SettingsGraph.Settings> {
            SettingsScreen(
                modifier = Modifier.fillMaxSize(),
                onNavigateBack = { navController.popBackStack() },
                onNavigateToTutorial = {
                    navController.navigate(Destination.SettingsGraph.AppearanceTutorialGraph)
                },
            )
        }
        appearanceTutorialGraph(navController = navController)
    }
}
