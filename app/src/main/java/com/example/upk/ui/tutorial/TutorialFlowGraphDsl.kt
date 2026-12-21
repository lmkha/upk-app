package com.example.upk.ui.tutorial

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.TutorialSegmentEntry
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.tutorial.domain.models.AlwaysEnabledTutorialSegmentCondition
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialSegmentCondition
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.ui.navigation.Destination
import kotlin.reflect.KClass

internal const val DEFAULT_TUTORIAL_TRANSITION_DURATION_MS = 150
internal const val DEFAULT_TUTORIAL_SEGMENT_TRANSITION_DURATION_MS = 120

@DslMarker
internal annotation class TutorialFlowDsl

internal data class TutorialSegmentSpec(
    val index: Int,
    val id: TutorialSegmentId,
    val route: Destination.Screen,
    val stepCount: Int,
    val isEnabled: TutorialSegmentCondition = AlwaysEnabledTutorialSegmentCondition,
    val overlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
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
    private val defaultOverlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
) {
    private val segments = mutableListOf<TutorialSegmentSpec>()
    private val destinationRegistrations =
        mutableListOf<(NavGraphBuilder, NavHostController, TutorialFlowGraphConfig, Int) -> Unit>()

    fun registerSegmentSpec(
        route: Destination.Screen,
        entry: TutorialSegmentEntry,
        isEnabled: ((TutorialSessionSnapshot) -> Boolean)? = null,
        overlayConfig: TutorialOverlayConfig? = null,
    ) {
        registerSegmentSpec(
            route = route,
            stepCount = entry.stepCount,
            id = entry.id,
            isEnabled = isEnabled,
            overlayConfig = overlayConfig,
        )
    }

    fun registerSegmentSpec(
        route: Destination.Screen,
        stepCount: Int,
        id: TutorialSegmentId = TutorialSegmentId("segment_${segments.size}"),
        isEnabled: ((TutorialSessionSnapshot) -> Boolean)? = null,
        overlayConfig: TutorialOverlayConfig? = null,
    ) {
        addSegment(
            route = route,
            id = id,
            stepCount = stepCount,
            isEnabled = isEnabled?.let(::TutorialSegmentCondition)
                ?: AlwaysEnabledTutorialSegmentCondition,
            overlayConfig = overlayConfig ?: defaultOverlayConfig,
        ) { _, _, _, _ -> }
    }

    internal fun addSegment(
        route: Destination.Screen,
        id: TutorialSegmentId,
        stepCount: Int,
        isEnabled: TutorialSegmentCondition,
        overlayConfig: TutorialOverlayConfig = defaultOverlayConfig,
        registerDestination: (NavGraphBuilder, NavHostController, TutorialFlowGraphConfig, Int) -> Unit,
    ) {
        require(segments.none { it.route == route }) {
            "Duplicate tutorial segment route: $route"
        }
        require(segments.none { it.id == id }) {
            "Duplicate tutorial segment id: ${id.value}"
        }
        segments += TutorialSegmentSpec(
            index = segments.size,
            id = id,
            route = route,
            stepCount = stepCount,
            isEnabled = isEnabled,
            overlayConfig = overlayConfig,
        )
        destinationRegistrations += registerDestination
    }

    inline fun <reified Route : Destination.Screen> segment(
        route: Route,
        entry: TutorialSegmentEntry,
        noinline isEnabled: ((TutorialSessionSnapshot) -> Boolean)? = null,
        overlayConfig: TutorialOverlayConfig? = null,
    ) {
        addSegment(
            route = route,
            id = entry.id,
            stepCount = entry.stepCount,
            isEnabled = isEnabled?.let(::TutorialSegmentCondition)
                ?: AlwaysEnabledTutorialSegmentCondition,
            overlayConfig = overlayConfig ?: defaultOverlayConfig,
        ) { navGraphBuilder, navController, config, segmentIndex ->
            navGraphBuilder.composable<Route> { backStackEntry ->
                TutorialSegmentHost(
                    navController = navController,
                    backStackEntry = backStackEntry,
                    config = config,
                    segmentIndex = segmentIndex,
                    entry = entry,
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
            segmentDescriptors = segments.map { segment ->
                TutorialSegmentDescriptor(
                    id = segment.id,
                    stepCount = segment.stepCount,
                    isEnabled = segment.isEnabled,
                )
            },
            segmentOverlayConfigs = segments.map { it.overlayConfig },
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

internal fun NavDestination.belongsToTutorialGraph(
    graphRouteClass: KClass<out Destination.Graph>,
): Boolean = hierarchy.any { it.hasRoute(graphRouteClass) }

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.isWithinTutorialGraph(
    graphRouteClass: KClass<out Destination.Graph>,
): Boolean = initialState.destination.belongsToTutorialGraph(graphRouteClass) &&
    targetState.destination.belongsToTutorialGraph(graphRouteClass)

internal inline fun <reified GraphRoute : Destination.Graph> NavGraphBuilder.tutorialFlowGraph(
    navController: NavHostController,
    flow: TutorialFlow,
    graphRoute: GraphRoute,
    transitionDurationMs: Int = DEFAULT_TUTORIAL_TRANSITION_DURATION_MS,
    enterTransitionDurationMs: Int = transitionDurationMs,
    segmentTransitionDurationMs: Int = DEFAULT_TUTORIAL_SEGMENT_TRANSITION_DURATION_MS,
    overlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
    builder: TutorialFlowGraphBuilder.() -> Unit,
) {
    val graphBuilder = TutorialFlowGraphBuilder(
        flow = flow,
        graphRoute = graphRoute,
        defaultOverlayConfig = overlayConfig,
    ).apply(builder)
    val definition = graphBuilder.build()
    val graphRouteClass = GraphRoute::class

    navigation<GraphRoute>(
        startDestination = definition.startDestination,
        enterTransition = {
            if (isWithinTutorialGraph(graphRouteClass)) {
                fadeIn(animationSpec = tween(segmentTransitionDurationMs))
            } else if (enterTransitionDurationMs <= 0) {
                EnterTransition.None
            } else {
                fadeIn(animationSpec = tween(enterTransitionDurationMs))
            }
        },
        exitTransition = {
            if (isWithinTutorialGraph(graphRouteClass)) {
                ExitTransition.KeepUntilTransitionsFinished
            } else {
                fadeOut(animationSpec = tween(transitionDurationMs))
            }
        },
        popEnterTransition = {
            val duration = if (isWithinTutorialGraph(graphRouteClass)) {
                segmentTransitionDurationMs
            } else {
                transitionDurationMs
            }
            fadeIn(animationSpec = tween(duration))
        },
        popExitTransition = { fadeOut(animationSpec = tween(transitionDurationMs)) },
    ) {
        graphBuilder.registerSegments(
            navGraphBuilder = this,
            navController = navController,
            config = definition.config,
        )
    }
}
