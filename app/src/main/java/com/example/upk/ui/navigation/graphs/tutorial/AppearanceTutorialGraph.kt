package com.example.upk.ui.navigation.graphs.tutorial

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.example.upk.home.ui.tutorial.opensettings.HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT
import com.example.upk.home.ui.tutorial.opensettings.HomeOpenSettingsTutorialScreen
import com.example.upk.settings.ui.tutorial.SETTINGS_TUTORIAL_STEP_COUNT
import com.example.upk.settings.ui.tutorial.SettingsTutorialScreen
import com.example.upk.settings.ui.tutorial.SettingsTutorialFlows
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.tutorial.tutorialFlowGraph

internal fun NavGraphBuilder.appearanceTutorialGraph(
    navController: NavHostController,
) {
    tutorialFlowGraph(
        navController = navController,
        flow = SettingsTutorialFlows.Appearance,
        graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
    ) {
        segment(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            stepCount = SETTINGS_TUTORIAL_STEP_COUNT,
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
                settleDelayMs = bindings.settleDelayMs,
                animateInitialReveal = bindings.animateInitialReveal,
                modifier = Modifier.fillMaxSize(),
            )
        }
        segment(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            stepCount = HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT,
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
                settleDelayMs = bindings.settleDelayMs,
                animateInitialReveal = bindings.animateInitialReveal,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
