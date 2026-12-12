package com.example.upk.ui.navigation.graphs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.upk.home.ui.HomeScreen
import com.example.upk.ui.navigation.Destination

internal fun NavGraphBuilder.mainGraph(
    onNavigateToSettings: () -> Unit,
) {
    navigation<Destination.MainGraph>(startDestination = Destination.MainGraph.Home) {
        composable<Destination.MainGraph.Home> {
            HomeScreen(
                modifier = Modifier.fillMaxSize(),
                onNavigateToSettings = onNavigateToSettings,
            )
        }
    }
}
