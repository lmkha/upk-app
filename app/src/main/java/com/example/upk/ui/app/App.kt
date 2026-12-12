package com.example.upk.ui.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.upk.home.ui.HomeScreen
import com.example.upk.home.ui.tutorial.opensettings.HomeOpenSettingsTutorialScreen
import com.example.upk.settings.ui.SettingsScreen
import com.example.upk.settings.ui.tutorial.SettingsTutorialScreen
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.navigation.toAnalyticsScreenName
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

@Composable
fun App(
    modifier: Modifier = Modifier,
    onIntent: (AppIntent) -> Unit,
) {
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnIntent by rememberUpdatedState(onIntent)

    LaunchedEffect(navController, lifecycleOwner) {
        navController.currentBackStackEntryFlow
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.RESUMED)
            .mapNotNull { entry -> entry.destination.toAnalyticsScreenName() }
            .distinctUntilChanged()
            .collect { screenName ->
                currentOnIntent(AppIntent.ScreenViewed(screenName))
            }
    }

    Scaffold(modifier = modifier) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.MainGraph,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            navigation<Destination.MainGraph>(startDestination = Destination.MainGraph.Home) {
                composable<Destination.MainGraph.Home> {
                    HomeScreen(
                        modifier = Modifier.fillMaxSize(),
                        onNavigateToSettings = { navController.navigate(Destination.SettingsGraph) },
                    )
                }
            }
            navigation<Destination.SettingsGraph>(startDestination = Destination.SettingsGraph.Settings) {
                composable<Destination.SettingsGraph.Settings> {
                    SettingsScreen(
                        modifier = Modifier.fillMaxSize(),
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToTutorial = {
                            navController.navigate(Destination.SettingsGraph.AppearanceTutorial)
                        },
                    )
                }
                composable<Destination.SettingsGraph.AppearanceTutorial> {
                    SettingsTutorialScreen(
                        onSegmentCompleted = {
                            navController.navigate(Destination.SettingsGraph.AppearanceHomeTutorial) {
                                popUpTo<Destination.SettingsGraph.AppearanceTutorial> {
                                    inclusive = true
                                }
                            }
                        },
                        onSkipped = {
                            navController.popBackStack<Destination.SettingsGraph.AppearanceTutorial>(
                                inclusive = true,
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                composable<Destination.SettingsGraph.AppearanceHomeTutorial> {
                    HomeOpenSettingsTutorialScreen(
                        onSegmentCompleted = {
                            navController.popBackStack<Destination.SettingsGraph.AppearanceHomeTutorial>(
                                inclusive = true,
                            )
                        },
                        onSkipped = {
                            navController.popBackStack<Destination.SettingsGraph.AppearanceHomeTutorial>(
                                inclusive = true,
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}