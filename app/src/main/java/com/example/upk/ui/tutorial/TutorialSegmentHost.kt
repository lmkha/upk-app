package com.example.upk.ui.tutorial

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.upk.core.ui.tutorial.TutorialSegmentEntry
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowPhase
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.ui.navigation.Destination
import kotlinx.coroutines.flow.StateFlow

internal data class TutorialFlowGraphConfig(
    val flow: TutorialFlow,
    val graphRoute: Destination.Graph,
    val segmentRoutes: List<Destination.Screen>,
    val segmentDescriptors: List<TutorialSegmentDescriptor>,
    val segmentOverlayConfigs: List<TutorialOverlayConfig> = List(segmentRoutes.size) {
        TutorialOverlayConfig.Default
    },
) {
    init {
        require(segmentRoutes.isNotEmpty()) { "segmentRoutes must not be empty" }
        require(segmentRoutes.size == segmentDescriptors.size) {
            "segmentRoutes and segmentDescriptors must have the same size"
        }
        require(segmentRoutes.size == segmentOverlayConfigs.size) {
            "segmentRoutes and segmentOverlayConfigs must have the same size"
        }
        require(segmentRoutes.distinct().size == segmentRoutes.size) {
            "segmentRoutes must not contain duplicate routes"
        }
        require(segmentDescriptors.map { it.id }.distinct().size == segmentDescriptors.size) {
            "segmentDescriptors must not contain duplicate TutorialSegmentId values"
        }
    }
}

internal sealed interface TutorialSegmentNavigationAction<out T : Any> {
    data object None : TutorialSegmentNavigationAction<Nothing>

    data class NavigateToSegment<T : Any>(
        val targetRoute: T,
    ) : TutorialSegmentNavigationAction<T>

    data object ExitFlow : TutorialSegmentNavigationAction<Nothing>
}

internal fun <T : Any> resolveTutorialSegmentNavigation(
    state: TutorialFlowState,
    sessionId: Long,
    segmentIndex: Int,
    segmentRoutes: List<T>,
): TutorialSegmentNavigationAction<T> {
    if (state.sessionId != sessionId) {
        return TutorialSegmentNavigationAction.None
    }
    return when (val phase = state.phase) {
        TutorialFlowPhase.Exited -> TutorialSegmentNavigationAction.ExitFlow
        is TutorialFlowPhase.Active -> {
            val targetIndex = phase.cursor.segmentIndex
            if (targetIndex != segmentIndex && targetIndex in segmentRoutes.indices) {
                TutorialSegmentNavigationAction.NavigateToSegment(
                    targetRoute = segmentRoutes[targetIndex],
                )
            } else {
                TutorialSegmentNavigationAction.None
            }
        }
        TutorialFlowPhase.Idle,
        is TutorialFlowPhase.Exiting,
        TutorialFlowPhase.Persisting,
        -> TutorialSegmentNavigationAction.None
    }
}

@Composable
internal fun TutorialSegmentHost(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry,
    config: TutorialFlowGraphConfig,
    segmentIndex: Int,
    entry: TutorialSegmentEntry,
) {
    require(segmentIndex in config.segmentRoutes.indices) {
        "segmentIndex $segmentIndex out of bounds for ${config.segmentRoutes.size} segments"
    }

    val graphEntry = remember(backStackEntry, config.graphRoute) {
        navController.getBackStackEntry(config.graphRoute)
    }
    val hostViewModel = hiltViewModel<
        TutorialFlowHostViewModel,
        TutorialFlowHostViewModel.Factory,
        >(
        viewModelStoreOwner = graphEntry,
        creationCallback = { factory ->
            factory.create(
                flow = config.flow,
                segments = config.segmentDescriptors,
            )
        },
    )
    val currentRoute = config.segmentRoutes[segmentIndex]

    TutorialSegmentHost(
        flowState = hostViewModel.state,
        sessionId = hostViewModel.sessionId,
        segmentIndex = segmentIndex,
        segmentRoutes = config.segmentRoutes,
        overlayConfig = config.segmentOverlayConfigs[segmentIndex],
        onNavigateToSegment = { targetRoute ->
            navController.navigate(targetRoute) {
                popUpTo(currentRoute) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        },
        onExitFlow = {
            navController.popBackStack(
                route = config.graphRoute,
                inclusive = true,
            )
        },
    ) {
        entry.Content(modifier = Modifier.fillMaxSize())
    }
}

@Composable
internal fun <T : Any> TutorialSegmentHost(
    flowState: StateFlow<TutorialFlowState>,
    sessionId: Long,
    segmentIndex: Int,
    segmentRoutes: List<T>,
    onNavigateToSegment: (T) -> Unit,
    onExitFlow: () -> Unit,
    overlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
    content: @Composable () -> Unit,
) {
    require(segmentIndex in segmentRoutes.indices) {
        "segmentIndex $segmentIndex out of bounds for ${segmentRoutes.size} segments"
    }

    val state by flowState.collectAsStateWithLifecycle()
    val currentOnNavigateToSegment by rememberUpdatedState(onNavigateToSegment)
    val currentOnExitFlow by rememberUpdatedState(onExitFlow)

    LaunchedEffect(
        state.sessionId,
        state.phase,
        sessionId,
        segmentIndex,
        segmentRoutes,
    ) {
        when (
            val action = resolveTutorialSegmentNavigation(
                state = state,
                sessionId = sessionId,
                segmentIndex = segmentIndex,
                segmentRoutes = segmentRoutes,
            )
        ) {
            TutorialSegmentNavigationAction.None -> Unit
            is TutorialSegmentNavigationAction.NavigateToSegment -> {
                currentOnNavigateToSegment(action.targetRoute)
            }
            TutorialSegmentNavigationAction.ExitFlow -> currentOnExitFlow()
        }
    }

    val effectiveSettleDelayMs = if (state.sessionId == sessionId && state.isSegmentTransition) {
        overlayConfig.motion.segmentHandoffSettleDelayMs
    } else {
        overlayConfig.motion.settleDelayMs
    }
    val resolvedOverlayConfig = remember(overlayConfig, effectiveSettleDelayMs) {
        if (overlayConfig.motion.settleDelayMs == effectiveSettleDelayMs) {
            overlayConfig
        } else {
            overlayConfig.copy(
                motion = overlayConfig.motion.copy(settleDelayMs = effectiveSettleDelayMs),
            )
        }
    }

    CompositionLocalProvider(LocalTutorialOverlayConfig provides resolvedOverlayConfig) {
        content()
    }
}
