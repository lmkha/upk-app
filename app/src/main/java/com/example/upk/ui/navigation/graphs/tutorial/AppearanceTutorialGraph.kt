package com.example.upk.ui.navigation.graphs.tutorial

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.upk.home.ui.tutorial.opensettings.HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT
import com.example.upk.home.ui.tutorial.opensettings.HomeOpenSettingsTutorialScreen
import com.example.upk.settings.ui.tutorial.SETTINGS_TUTORIAL_STEP_COUNT
import com.example.upk.settings.ui.tutorial.SettingsTutorialScreen
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.tutorial.TutorialFlowGraphConfig
import com.example.upk.ui.tutorial.TutorialSegmentHost

private const val TUTORIAL_TRANSITION_DURATION_MS = 150

private val AppearanceTutorialConfig = TutorialFlowGraphConfig(
    flow = TutorialFlow.SETTINGS_APPEARANCE,
    graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
    segmentRoutes = listOf(
        Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
        Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
    ),
    segmentStepCounts = listOf(
        SETTINGS_TUTORIAL_STEP_COUNT,
        HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT,
    ),
)

internal fun NavGraphBuilder.appearanceTutorialGraph(
    navController: NavHostController,
) {
    navigation<Destination.SettingsGraph.AppearanceTutorialGraph>(
        startDestination = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
        enterTransition = { fadeIn(animationSpec = tween(TUTORIAL_TRANSITION_DURATION_MS)) },
        exitTransition = { fadeOut(animationSpec = tween(TUTORIAL_TRANSITION_DURATION_MS)) },
        popEnterTransition = { fadeIn(animationSpec = tween(TUTORIAL_TRANSITION_DURATION_MS)) },
        popExitTransition = { fadeOut(animationSpec = tween(TUTORIAL_TRANSITION_DURATION_MS)) },
    ) {
        composable<Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep> { backStackEntry ->
            TutorialSegmentHost(
                navController = navController,
                backStackEntry = backStackEntry,
                config = AppearanceTutorialConfig,
                segmentIndex = 0,
            ) { bindings ->
                SettingsTutorialScreen(
                    onSegmentCompleted = bindings.onSegmentCompleted,
                    onSkipped = bindings.onSkipped,
                    progress = bindings.progress,
                    isFinalSegment = bindings.isFinalSegment,
                    canGoBackToPreviousSegment = bindings.canGoBackToPreviousSegment,
                    startAtLastStep = bindings.startAtLastStep,
                    onPreviousSegment = bindings.onPreviousSegment,
                    onStepChanged = bindings.onStepChanged,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composable<Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep> { backStackEntry ->
            TutorialSegmentHost(
                navController = navController,
                backStackEntry = backStackEntry,
                config = AppearanceTutorialConfig,
                segmentIndex = 1,
            ) { bindings ->
                HomeOpenSettingsTutorialScreen(
                    onSegmentCompleted = bindings.onSegmentCompleted,
                    onSkipped = bindings.onSkipped,
                    progress = bindings.progress,
                    isFinalSegment = bindings.isFinalSegment,
                    canGoBackToPreviousSegment = bindings.canGoBackToPreviousSegment,
                    startAtLastStep = bindings.startAtLastStep,
                    onPreviousSegment = bindings.onPreviousSegment,
                    onStepChanged = bindings.onStepChanged,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
