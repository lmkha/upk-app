package com.example.upk.ui.navigation.graphs

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.upk.settings.ui.SettingsScreen
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.navigation.graphs.tutorial.appearanceTutorialGraph
import com.example.upk.ui.tutorial.belongsToTutorialGraph

internal fun NavGraphBuilder.settingsGraph(
    navController: NavHostController,
) {
    navigation<Destination.SettingsGraph>(startDestination = Destination.SettingsGraph.Settings) {
        composable<Destination.SettingsGraph.Settings>(
            exitTransition = {
                if (
                    targetState.destination.belongsToTutorialGraph(
                        Destination.SettingsGraph.AppearanceTutorialGraph::class,
                    )
                ) {
                    ExitTransition.KeepUntilTransitionsFinished
                } else {
                    null
                }
            },
            popEnterTransition = {
                if (
                    initialState.destination.belongsToTutorialGraph(
                        Destination.SettingsGraph.AppearanceTutorialGraph::class,
                    )
                ) {
                    EnterTransition.None
                } else {
                    null
                }
            },
        ) {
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
