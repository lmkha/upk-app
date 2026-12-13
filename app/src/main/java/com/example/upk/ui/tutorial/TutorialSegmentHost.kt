package com.example.upk.ui.tutorial

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.TutorialSegmentController
import com.example.upk.core.ui.tutorial.TutorialSegmentEntry
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination

internal data class TutorialFlowGraphConfig(
    val flow: TutorialFlow,
    val graphRoute: Destination.Graph,
    val segmentRoutes: List<Destination.Screen>,
    val segmentStepCounts: List<Int>,
    val segmentConditions: List<TutorialSegmentCondition> = List(segmentRoutes.size) {
        AlwaysEnabledTutorialSegmentCondition
    },
    val segmentOverlayConfigs: List<TutorialOverlayConfig> = List(segmentRoutes.size) {
        TutorialOverlayConfig.Default
    },
) {
    init {
        require(segmentRoutes.isNotEmpty()) { "segmentRoutes must not be empty" }
        require(segmentRoutes.size == segmentStepCounts.size) {
            "segmentRoutes and segmentStepCounts must have the same size"
        }
        require(segmentRoutes.size == segmentConditions.size) {
            "segmentRoutes and segmentConditions must have the same size"
        }
        require(segmentRoutes.size == segmentOverlayConfigs.size) {
            "segmentRoutes and segmentOverlayConfigs must have the same size"
        }
        require(segmentStepCounts.all { it > 0 }) {
            "Each segment step count must be positive"
        }
        require(segmentRoutes.distinct().size == segmentRoutes.size) {
            "segmentRoutes must not contain duplicate routes"
        }
    }

    val segmentDescriptors: List<TutorialSegmentDescriptor>
        get() = segmentStepCounts.zip(segmentConditions) { stepCount, condition ->
            TutorialSegmentDescriptor(
                stepCount = stepCount,
                isEnabled = condition,
            )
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
    state: TutorialFlowUiState,
    segmentIndex: Int,
    segmentRoutes: List<T>,
): TutorialSegmentNavigationAction<T> = when (val phase = state.phase) {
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
    is TutorialFlowPhase.Exiting,
    TutorialFlowPhase.Persisting,
    -> TutorialSegmentNavigationAction.None
}

@Stable
private class CoordinatorTutorialSegmentController(
    private val coordinator: TutorialFlowCoordinatorViewModel,
    private val segmentIndex: Int,
    override val activeStepIndex: Int?,
    override val progress: TutorialProgress?,
    override val canGoBack: Boolean,
    override val isFinalStep: Boolean,
    override val session: TutorialSessionSnapshot,
) : TutorialSegmentController {
    override fun next() {
        coordinator.onIntent(TutorialFlowIntent.NextRequested(segmentIndex = segmentIndex))
    }

    override fun previous() {
        coordinator.onIntent(TutorialFlowIntent.PreviousRequested(segmentIndex = segmentIndex))
    }

    override fun skip() {
        coordinator.onIntent(TutorialFlowIntent.SkipRequested(segmentIndex = segmentIndex))
    }

    override fun onExitAnimationFinished() {
        coordinator.onIntent(TutorialFlowIntent.ExitAnimationFinished(segmentIndex = segmentIndex))
    }

    override fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    ) {
        coordinator.onIntent(TutorialFlowIntent.UpdateSessionValue(key = key, value = value))
    }

    override fun clearSession(key: TutorialSessionKey<*>) {
        coordinator.onIntent(TutorialFlowIntent.ClearSessionValue(key = key))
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
    val coordinator = hiltViewModel<
        TutorialFlowCoordinatorViewModel,
        TutorialFlowCoordinatorViewModel.Factory,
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
        coordinator = coordinator,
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
    ) { controller ->
        entry.Content(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun <T : Any> TutorialSegmentHost(
    coordinator: TutorialFlowCoordinatorViewModel,
    segmentIndex: Int,
    segmentRoutes: List<T>,
    onNavigateToSegment: (T) -> Unit,
    onExitFlow: () -> Unit,
    overlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
    content: @Composable (TutorialSegmentController) -> Unit,
) {
    require(segmentIndex in segmentRoutes.indices) {
        "segmentIndex $segmentIndex out of bounds for ${segmentRoutes.size} segments"
    }

    val coordinatorState by coordinator.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateToSegment by rememberUpdatedState(onNavigateToSegment)
    val currentOnExitFlow by rememberUpdatedState(onExitFlow)

    LaunchedEffect(
        coordinatorState.phase,
        segmentIndex,
        segmentRoutes,
    ) {
        when (
            val action = resolveTutorialSegmentNavigation(
                state = coordinatorState,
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

    val activeStepIndex = coordinatorState.activeStepIndexFor(segmentIndex)
    val controller = remember(
        coordinator,
        segmentIndex,
        activeStepIndex,
        coordinatorState.progress,
        coordinatorState.canGoBack,
        coordinatorState.isFinalStep,
        coordinatorState.session,
    ) {
        CoordinatorTutorialSegmentController(
            coordinator = coordinator,
            segmentIndex = segmentIndex,
            activeStepIndex = activeStepIndex,
            progress = coordinatorState.progress,
            canGoBack = coordinatorState.canGoBack,
            isFinalStep = coordinatorState.isFinalStep,
            session = coordinatorState.session,
        )
    }

    val effectiveSettleDelayMs = if (coordinatorState.isSegmentTransition) {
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
        content(controller)
    }
}
