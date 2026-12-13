package com.example.upk.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.model.LocalTutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialOverlayConfig
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.ui.navigation.Destination

internal interface TutorialSessionWriter {
    operator fun <T : Any> set(
        key: TutorialSessionKey<T>,
        value: T,
    )

    fun clear(key: TutorialSessionKey<*>)
}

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

internal data class TutorialSegmentBindings(
    val progress: TutorialProgress,
    val isFinalSegment: Boolean,
    val canGoBackToPreviousSegment: Boolean,
    val startAtLastStep: Boolean,
    val isSegmentTransition: Boolean,
    val session: TutorialSessionSnapshot,
    val onUpdateSession: TutorialSessionWriter,
    val onSegmentCompleted: () -> Unit,
    val onSkipped: () -> Unit,
    val onPreviousSegment: () -> Unit,
    val onStepChanged: (Int) -> Unit,
)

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
): TutorialSegmentNavigationAction<T> {
    if (state.isFlowExited) {
        return TutorialSegmentNavigationAction.ExitFlow
    }
    if (state.activeSegmentIndex != segmentIndex && state.activeSegmentIndex in segmentRoutes.indices) {
        return TutorialSegmentNavigationAction.NavigateToSegment(
            targetRoute = segmentRoutes[state.activeSegmentIndex],
        )
    }
    return TutorialSegmentNavigationAction.None
}

@Composable
internal fun TutorialSegmentHost(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry,
    config: TutorialFlowGraphConfig,
    segmentIndex: Int,
    content: @Composable (TutorialSegmentBindings) -> Unit,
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
        content = content,
    )
}

@Composable
internal fun <T : Any> TutorialSegmentHost(
    coordinator: TutorialFlowCoordinatorViewModel,
    segmentIndex: Int,
    segmentRoutes: List<T>,
    onNavigateToSegment: (T) -> Unit,
    onExitFlow: () -> Unit,
    overlayConfig: TutorialOverlayConfig = TutorialOverlayConfig.Default,
    content: @Composable (TutorialSegmentBindings) -> Unit,
) {
    require(segmentIndex in segmentRoutes.indices) {
        "segmentIndex $segmentIndex out of bounds for ${segmentRoutes.size} segments"
    }

    val coordinatorState by coordinator.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateToSegment by rememberUpdatedState(onNavigateToSegment)
    val currentOnExitFlow by rememberUpdatedState(onExitFlow)

    LaunchedEffect(
        coordinatorState.activeSegmentIndex,
        coordinatorState.isFlowExited,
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

    val sessionWriter = remember(coordinator) {
        object : TutorialSessionWriter {
            override fun <T : Any> set(
                key: TutorialSessionKey<T>,
                value: T,
            ) {
                coordinator.onIntent(
                    TutorialFlowIntent.UpdateSessionValue(
                        key = key,
                        value = value,
                    ),
                )
            }

            override fun clear(key: TutorialSessionKey<*>) {
                coordinator.onIntent(TutorialFlowIntent.ClearSessionValue(key = key))
            }
        }
    }

    val bindings = remember(
        coordinator,
        coordinatorState.progress,
        coordinatorState.enterAtLastStep,
        coordinatorState.isSegmentTransition,
        coordinatorState.session,
        coordinatorState.enabledSegmentIndices,
        segmentIndex,
        sessionWriter,
    ) {
        TutorialSegmentBindings(
            progress = coordinatorState.progress,
            // Derive segment position flags from segmentIndex against enabled segments so labels don't flicker during fade-out.
            isFinalSegment = coordinatorState.isLastEnabledSegment(segmentIndex),
            canGoBackToPreviousSegment = coordinatorState.hasPreviousEnabledSegment(segmentIndex),
            startAtLastStep = coordinatorState.enterAtLastStep,
            isSegmentTransition = coordinatorState.isSegmentTransition,
            session = coordinatorState.session,
            onUpdateSession = sessionWriter,
            onSegmentCompleted = {
                coordinator.onIntent(
                    TutorialFlowIntent.SegmentCompleted(segmentIndex = segmentIndex),
                )
            },
            onSkipped = {
                coordinator.onIntent(TutorialFlowIntent.FlowSkipped)
            },
            onPreviousSegment = {
                coordinator.onIntent(
                    TutorialFlowIntent.PreviousSegmentRequested(segmentIndex = segmentIndex),
                )
            },
            onStepChanged = { stepIndex ->
                coordinator.onIntent(
                    TutorialFlowIntent.StepChanged(
                        segmentIndex = segmentIndex,
                        localStepIndex = stepIndex,
                    ),
                )
            },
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
        content(bindings)
    }
}
