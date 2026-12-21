package com.example.upk.ui.navigation.graphs.tutorial

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.example.upk.home.ui.tutorial.opensettings.HomeOpenSettingsTutorialSegment
import com.example.upk.settings.ui.tutorial.SettingsTutorialFlows
import com.example.upk.settings.ui.tutorial.SettingsTutorialSegment
import com.example.upk.ui.navigation.Destination
import com.example.upk.ui.tutorial.tutorialFlowGraph

internal fun NavGraphBuilder.appearanceTutorialGraph(
    navController: NavHostController,
) {
    tutorialFlowGraph(
        navController = navController,
        flow = SettingsTutorialFlows.Appearance,
        graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
        enterTransitionDurationMs = 0,
    ) {
        segment(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            entry = SettingsTutorialSegment,
        )
        segment(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            entry = HomeOpenSettingsTutorialSegment,
        )
    }
}
