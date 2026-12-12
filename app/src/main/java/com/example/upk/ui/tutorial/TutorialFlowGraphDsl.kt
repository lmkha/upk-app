package com.example.upk.ui.tutorial

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination

internal const val DEFAULT_TUTORIAL_TRANSITION_DURATION_MS = 150

@DslMarker
internal annotation class TutorialFlowDsl

internal data class TutorialSegmentSpec(
    val index: Int,
    val route: Destination.Screen,
    val stepCount: Int,
    val isEnabled: TutorialSegmentCondition = AlwaysEnabledTutorialSegmentCondition,
) {
    init {
        require(index >= 0) { "segment index must be non-negative" }
        require(stepCount > 0) { "segment stepCount must be positive" }
    }
}

internal data class TutorialFlowGraphDefinition(
    val config: TutorialFlowGraphConfig,
    val startDestination: Destination.Screen,
    val segments: List<TutorialSegmentSpec>,
)

@TutorialFlowDsl
internal class TutorialFlowGraphBuilder(
    private val flow: TutorialFlow,
    private val graphRoute: Destination.Graph,
) {
    private val segments = mutableListOf<TutorialSegmentSpec>()
    private val destinationRegistrations =
        mutableListOf<(NavGraphBuilder, NavHostController, TutorialFlowGraphConfig, Int) -> Unit>()

    fun registerSegmentSpec(
        route: Destination.Screen,
        stepCount: Int,
        isEnabled: ((TutorialSessionSnapshot) -> Boolean)? = null,
    ) {
        addSegment(
            route = route,
            stepCount = stepCount,
            isEnabled = isEnabled?.let(::TutorialSegmentCondition)
                ?: AlwaysEnabledTutorialSegmentCondition,
        ) { _, _, _, _ -> }
    }

    internal fun addSegment(
        route: Destination.Screen,
        stepCount: Int,
        isEnabled: TutorialSegmentCondition,
        registerDestination: (NavGraphBuilder, NavHostController, TutorialFlowGraphConfig, Int) -> Unit,
    ) {
        require(segments.none { it.route == route }) {
            "Duplicate tutorial segment route: $route"
        }
        segments += TutorialSegmentSpec(
            index = segments.size,
            route = route,
            stepCount = stepCount,
            isEnabled = isEnabled,
        )
        destinationRegistrations += registerDestination
    }

    inline fun <reified Route : Destination.Screen> segment(
        route: Route,
        stepCount: Int,
        noinline isEnabled: ((TutorialSessionSnapshot) -> Boolean)? = null,
        noinline content: @Composable (TutorialSegmentBindings) -> Unit,
    ) {
        addSegment(
            route = route,
            stepCount = stepCount,
            isEnabled = isEnabled?.let(::TutorialSegmentCondition)
                ?: AlwaysEnabledTutorialSegmentCondition,
        ) { navGraphBuilder, navController, config, segmentIndex ->
            navGraphBuilder.composable<Route> { backStackEntry ->
                TutorialSegmentHost(
                    navController = navController,
                    backStackEntry = backStackEntry,
                    config = config,
                    segmentIndex = segmentIndex,
                    content = content,
                )
            }
        }
    }

    fun build(): TutorialFlowGraphDefinition {
        require(segments.isNotEmpty()) { "Tutorial flow must declare at least one segment" }
        val startSegment = segments.firstOrNull { segment ->
            segment.isEnabled.isEnabled(TutorialSessionSnapshot.Empty)
        }
        requireNotNull(startSegment) {
            "Tutorial flow must have at least one enabled segment"
        }
        val config = TutorialFlowGraphConfig(
            flow = flow,
            graphRoute = graphRoute,
            segmentRoutes = segments.map { it.route },
            segmentStepCounts = segments.map { it.stepCount },
            segmentConditions = segments.map { it.isEnabled },
        )
        return TutorialFlowGraphDefinition(
            config = config,
            startDestination = startSegment.route,
            segments = segments.toList(),
        )
    }

    internal fun registerSegments(
        navGraphBuilder: NavGraphBuilder,
        navController: NavHostController,
        config: TutorialFlowGraphConfig,
    ) {
        destinationRegistrations.forEachIndexed { segmentIndex, register ->
            register(navGraphBuilder, navController, config, segmentIndex)
        }
    }
}

internal inline fun <reified GraphRoute : Destination.Graph> NavGraphBuilder.tutorialFlowGraph(
    navController: NavHostController,
    flow: TutorialFlow,
    graphRoute: GraphRoute,
    transitionDurationMs: Int = DEFAULT_TUTORIAL_TRANSITION_DURATION_MS,
    builder: TutorialFlowGraphBuilder.() -> Unit,
) {
    val graphBuilder = TutorialFlowGraphBuilder(
        flow = flow,
        graphRoute = graphRoute,
    ).apply(builder)
    val definition = graphBuilder.build()

    navigation<GraphRoute>(
        startDestination = definition.startDestination,
        enterTransition = { fadeIn(animationSpec = tween(transitionDurationMs)) },
        exitTransition = { fadeOut(animationSpec = tween(transitionDurationMs)) },
        popEnterTransition = { fadeIn(animationSpec = tween(transitionDurationMs)) },
        popExitTransition = { fadeOut(animationSpec = tween(transitionDurationMs)) },
    ) {
        graphBuilder.registerSegments(
            navGraphBuilder = this,
            navController = navController,
            config = definition.config,
        )
    }
}
