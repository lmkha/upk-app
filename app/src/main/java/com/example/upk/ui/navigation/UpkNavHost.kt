package com.example.upk.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.example.upk.ui.navigation.graphs.mainGraph
import com.example.upk.ui.navigation.graphs.settingsGraph

@Composable
internal fun UpkNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Destination.MainGraph,
        modifier = modifier,
    ) {
        mainGraph(
            onNavigateToSettings = { navController.navigate(Destination.SettingsGraph) },
        )
        settingsGraph(navController = navController)
    }
}
