package com.example.upk.ui.app

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.upk.home.ui.HomeScreen
import com.example.upk.home.ui.tutorial.opensettings.HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT
import com.example.upk.home.ui.tutorial.opensettings.HomeOpenSettingsTutorialScreen
import com.example.upk.settings.ui.SettingsScreen
import com.example.upk.settings.ui.tutorial.SETTINGS_TUTORIAL_STEP_COUNT
import com.example.upk.settings.ui.tutorial.SettingsTutorialScreen
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.navigation.toAnalyticsScreenName
import com.example.upk.ui.tutorial.TutorialFlowCoordinatorViewModel
import com.example.upk.ui.tutorial.TutorialFlowIntent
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
                            navController.navigate(Destination.SettingsGraph.AppearanceTutorialGraph)
                        },
                    )
                }
                navigation<Destination.SettingsGraph.AppearanceTutorialGraph>(
                    startDestination = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                    enterTransition = { fadeIn(animationSpec = tween(150)) },
                    exitTransition = { fadeOut(animationSpec = tween(150)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(150)) },
                    popExitTransition = { fadeOut(animationSpec = tween(150)) },
                ) {
                    composable<Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep> { backStackEntry ->
                        val coordinator = rememberAppearanceTutorialCoordinator(
                            navController = navController,
                            backStackEntry = backStackEntry,
                        )
                        val coordinatorState by coordinator.uiState.collectAsStateWithLifecycle()

                        LaunchedEffect(coordinatorState.activeSegmentIndex) {
                            if (coordinatorState.activeSegmentIndex == 1) {
                                navController.navigate(
                                    Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
                                ) {
                                    popUpTo<Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep> {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }

                        LaunchedEffect(coordinatorState.isFlowExited) {
                            if (coordinatorState.isFlowExited) {
                                navController.popBackStack<Destination.SettingsGraph.AppearanceTutorialGraph>(
                                    inclusive = true,
                                )
                            }
                        }

                        SettingsTutorialScreen(
                            onSegmentCompleted = {
                                coordinator.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 0))
                            },
                            onSkipped = {
                                coordinator.onIntent(TutorialFlowIntent.FlowSkipped)
                            },
                            progress = coordinatorState.progress,
                            isFinalSegment = false,
                            canGoBackToPreviousSegment = false,
                            startAtLastStep = coordinatorState.enterAtLastStep,
                            onPreviousSegment = {
                                coordinator.onIntent(
                                    TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 0),
                                )
                            },
                            onStepChanged = { stepIndex ->
                                coordinator.onIntent(
                                    TutorialFlowIntent.StepChanged(
                                        segmentIndex = 0,
                                        localStepIndex = stepIndex,
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    composable<Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep> { backStackEntry ->
                        val coordinator = rememberAppearanceTutorialCoordinator(
                            navController = navController,
                            backStackEntry = backStackEntry,
                        )
                        val coordinatorState by coordinator.uiState.collectAsStateWithLifecycle()

                        LaunchedEffect(coordinatorState.activeSegmentIndex) {
                            if (coordinatorState.activeSegmentIndex == 0) {
                                navController.navigate(
                                    Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
                                ) {
                                    popUpTo<Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep> {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }

                        LaunchedEffect(coordinatorState.isFlowExited) {
                            if (coordinatorState.isFlowExited) {
                                navController.popBackStack<Destination.SettingsGraph.AppearanceTutorialGraph>(
                                    inclusive = true,
                                )
                            }
                        }

                        HomeOpenSettingsTutorialScreen(
                            onSegmentCompleted = {
                                coordinator.onIntent(TutorialFlowIntent.SegmentCompleted(segmentIndex = 1))
                            },
                            onSkipped = {
                                coordinator.onIntent(TutorialFlowIntent.FlowSkipped)
                            },
                            progress = coordinatorState.progress,
                            isFinalSegment = true,
                            canGoBackToPreviousSegment = true,
                            startAtLastStep = coordinatorState.enterAtLastStep,
                            onPreviousSegment = {
                                coordinator.onIntent(
                                    TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = 1),
                                )
                            },
                            onStepChanged = { stepIndex ->
                                coordinator.onIntent(
                                    TutorialFlowIntent.StepChanged(
                                        segmentIndex = 1,
                                        localStepIndex = stepIndex,
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberAppearanceTutorialCoordinator(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry,
): TutorialFlowCoordinatorViewModel {
    val graphEntry = remember(backStackEntry) {
        navController.getBackStackEntry(Destination.SettingsGraph.AppearanceTutorialGraph)
    }
    return hiltViewModel<
        TutorialFlowCoordinatorViewModel,
        TutorialFlowCoordinatorViewModel.Factory,
        >(
        viewModelStoreOwner = graphEntry,
        creationCallback = { factory ->
            factory.create(
                flow = TutorialFlow.SETTINGS_APPEARANCE,
                segmentStepCounts = listOf(
                    SETTINGS_TUTORIAL_STEP_COUNT,
                    HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT,
                ),
            )
        },
    )
}
