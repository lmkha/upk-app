package com.example.upk.tutorial.data.repository

import com.example.upk.core.analytics.AnalyticsEvent
import com.example.upk.core.analytics.AnalyticsTracker
import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.common.ApplicationScope
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.tutorial.domain.models.TutorialCursor
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.models.TutorialFlowPhase
import com.example.upk.tutorial.domain.models.TutorialFlowState
import com.example.upk.tutorial.domain.models.TutorialPendingTransition
import com.example.upk.tutorial.domain.models.TutorialSegmentCondition
import com.example.upk.tutorial.domain.models.TutorialSegmentDescriptor
import com.example.upk.tutorial.domain.repository.TutorialFlowSessionManager
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private data class PersistRequest(
    val flow: TutorialFlow,
    val sessionId: Long,
    val event: AnalyticsEvent,
)

/**
 * Application-wide singleton runtime managing the currently active tutorial flow session.
 */
@Singleton
class TutorialFlowSessionManagerImpl @Inject constructor(
    private val completeTutorialUseCase: CompleteTutorialUseCase,
    private val analyticsTracker: AnalyticsTracker,
    @ApplicationScope applicationScope: CoroutineScope,
) : TutorialFlowSessionManager {

    private val scope: CoroutineScope = applicationScope
    private val stateLock = Any()

    private var nextSessionId: Long = 0L
    private var activeFlow: TutorialFlow? = null
    private var segmentConditions: List<TutorialSegmentCondition> = emptyList()

    private val _state = MutableStateFlow(TutorialFlowState())
    override val state: StateFlow<TutorialFlowState> = _state.asStateFlow()

    override fun start(
        flow: TutorialFlow,
        segments: List<TutorialSegmentDescriptor>,
    ): Long {
        require(segments.isNotEmpty()) { "segments must not be empty" }
        require(segments.all { it.stepCount >= 1 }) { "Each segment must have at least 1 step" }
        val segmentIds = segments.map { it.id }
        require(segmentIds.distinct().size == segmentIds.size) {
            "segments must not contain duplicate TutorialSegmentId values"
        }

        val conditions = segments.map { it.isEnabled }
        val initialEnabled = computeEnabledSegmentIndices(
            conditions = conditions,
            session = TutorialSessionSnapshot.Empty,
        )
        require(initialEnabled.isNotEmpty()) {
            "At least one tutorial segment must be enabled"
        }

        synchronized(stateLock) {
            nextSessionId += 1L
            val newSessionId = nextSessionId
            activeFlow = flow
            segmentConditions = conditions
            _state.value = TutorialFlowState(
                sessionId = newSessionId,
                phase = TutorialFlowPhase.Active(
                    TutorialCursor(
                        segmentIndex = initialEnabled.first(),
                        stepIndex = 0,
                    ),
                ),
                segmentIds = segmentIds,
                segmentStepCounts = segments.map { it.stepCount },
                enabledSegmentIndices = initialEnabled,
                session = TutorialSessionSnapshot.Empty,
                isSegmentTransition = false,
            )
            return newSessionId
        }
    }

    override fun clear(sessionId: Long) {
        synchronized(stateLock) {
            if (_state.value.sessionId != sessionId) return
            activeFlow = null
            segmentConditions = emptyList()
            _state.value = TutorialFlowState()
        }
    }

    override fun observeSegment(segmentId: TutorialSegmentId): Flow<TutorialSegmentSnapshot> =
        state.map { it.snapshotFor(segmentId) }.distinctUntilChanged()

    override fun next(segmentId: TutorialSegmentId) {
        updateState { currentState ->
            val activePhase = currentState.phase as? TutorialFlowPhase.Active
                ?: return@updateState currentState
            val cursor = activePhase.cursor
            val segmentIndex = currentState.segmentIds.indexOf(segmentId)
            if (segmentIndex < 0 || segmentIndex != cursor.segmentIndex) {
                return@updateState currentState
            }

            val lastStepIndex = currentState.segmentStepCounts[cursor.segmentIndex] - 1
            val nextPhase = if (cursor.stepIndex < lastStepIndex) {
                TutorialFlowPhase.Active(
                    cursor.copy(stepIndex = cursor.stepIndex + 1),
                )
            } else {
                val nextEnabledIndex = currentState.enabledSegmentIndices.firstOrNull {
                    it > cursor.segmentIndex
                }
                val pending = if (nextEnabledIndex != null) {
                    TutorialPendingTransition.MoveTo(
                        target = TutorialCursor(segmentIndex = nextEnabledIndex, stepIndex = 0),
                    )
                } else {
                    TutorialPendingTransition.CompleteFlow
                }
                TutorialFlowPhase.Exiting(
                    fromSegmentIndex = cursor.segmentIndex,
                    fromStepIndex = cursor.stepIndex,
                    pending = pending,
                )
            }

            currentState.copy(phase = nextPhase)
        }
    }

    override fun previous(segmentId: TutorialSegmentId) {
        updateState { currentState ->
            val activePhase = currentState.phase as? TutorialFlowPhase.Active
                ?: return@updateState currentState
            val cursor = activePhase.cursor
            val segmentIndex = currentState.segmentIds.indexOf(segmentId)
            if (segmentIndex < 0 || segmentIndex != cursor.segmentIndex) {
                return@updateState currentState
            }

            val nextPhase = if (cursor.stepIndex > 0) {
                TutorialFlowPhase.Active(
                    cursor.copy(stepIndex = cursor.stepIndex - 1),
                )
            } else {
                val previousEnabledIndex = currentState.enabledSegmentIndices.lastOrNull {
                    it < cursor.segmentIndex
                } ?: return@updateState currentState
                val previousLastStepIndex = currentState.segmentStepCounts[previousEnabledIndex] - 1
                TutorialFlowPhase.Exiting(
                    fromSegmentIndex = cursor.segmentIndex,
                    fromStepIndex = cursor.stepIndex,
                    pending = TutorialPendingTransition.MoveTo(
                        target = TutorialCursor(
                            segmentIndex = previousEnabledIndex,
                            stepIndex = previousLastStepIndex,
                        ),
                    ),
                )
            }

            currentState.copy(phase = nextPhase)
        }
    }

    override fun skip(segmentId: TutorialSegmentId) {
        updateState { currentState ->
            val activePhase = currentState.phase as? TutorialFlowPhase.Active
                ?: return@updateState currentState
            val cursor = activePhase.cursor
            val segmentIndex = currentState.segmentIds.indexOf(segmentId)
            if (segmentIndex < 0 || segmentIndex != cursor.segmentIndex) {
                return@updateState currentState
            }

            currentState.copy(
                phase = TutorialFlowPhase.Exiting(
                    fromSegmentIndex = cursor.segmentIndex,
                    fromStepIndex = cursor.stepIndex,
                    pending = TutorialPendingTransition.SkipFlow(
                        globalStepAtSkip = currentState.currentGlobalStep,
                    ),
                ),
            )
        }
    }

    override fun onExitAnimationFinished(segmentId: TutorialSegmentId) {
        val persistRequest: PersistRequest? = synchronized(stateLock) {
            val currentState = _state.value
            val exitingPhase = currentState.phase as? TutorialFlowPhase.Exiting ?: return
            val segmentIndex = currentState.segmentIds.indexOf(segmentId)
            if (segmentIndex < 0 || segmentIndex != exitingPhase.fromSegmentIndex) return

            when (val pending = exitingPhase.pending) {
                is TutorialPendingTransition.MoveTo -> {
                    _state.value = currentState.copy(
                        phase = TutorialFlowPhase.Active(pending.target),
                        isSegmentTransition = true,
                    )
                    null
                }
                TutorialPendingTransition.CompleteFlow -> {
                    val flowToPersist = activeFlow ?: return
                    _state.value = currentState.copy(phase = TutorialFlowPhase.Persisting)
                    PersistRequest(
                        flow = flowToPersist,
                        sessionId = currentState.sessionId,
                        event = AppAnalyticsEvent.TutorialCompleted(flowKey = flowToPersist.key),
                    )
                }
                is TutorialPendingTransition.SkipFlow -> {
                    val flowToPersist = activeFlow ?: return
                    _state.value = currentState.copy(phase = TutorialFlowPhase.Persisting)
                    PersistRequest(
                        flow = flowToPersist,
                        sessionId = currentState.sessionId,
                        event = AppAnalyticsEvent.TutorialSkipped(
                            flowKey = flowToPersist.key,
                            stepIndex = pending.globalStepAtSkip,
                        ),
                    )
                }
            }
        }

        if (persistRequest != null) {
            launchPersistence(persistRequest)
        }
    }

    override fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    ) {
        updateState { currentState ->
            val activePhase = currentState.phase as? TutorialFlowPhase.Active
                ?: return@updateState currentState
            val updatedSession = currentState.session.withValue(key, value)
            val updatedEnabled = computeEnabledSegmentIndices(
                conditions = segmentConditions,
                session = updatedSession,
                fallbackIndex = activePhase.cursor.segmentIndex,
            )
            currentState.copy(
                session = updatedSession,
                enabledSegmentIndices = updatedEnabled,
            )
        }
    }

    override fun clearSession(key: TutorialSessionKey<*>) {
        updateState { currentState ->
            val activePhase = currentState.phase as? TutorialFlowPhase.Active
                ?: return@updateState currentState
            val updatedSession = currentState.session.withoutValue(key)
            val updatedEnabled = computeEnabledSegmentIndices(
                conditions = segmentConditions,
                session = updatedSession,
                fallbackIndex = activePhase.cursor.segmentIndex,
            )
            currentState.copy(
                session = updatedSession,
                enabledSegmentIndices = updatedEnabled,
            )
        }
    }

    private fun launchPersistence(request: PersistRequest) {
        scope.launch {
            try {
                completeTutorialUseCase(request.flow)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Keep flow excitable even if persistence fails.
            }
            analyticsTracker.logEvent(request.event)
            updateState { current ->
                if (
                    current.sessionId == request.sessionId &&
                    current.phase == TutorialFlowPhase.Persisting
                ) {
                    current.copy(phase = TutorialFlowPhase.Exited)
                } else {
                    current
                }
            }
        }
    }

    private inline fun updateState(
        transform: (TutorialFlowState) -> TutorialFlowState,
    ) {
        synchronized(stateLock) {
            _state.value = transform(_state.value)
        }
    }

    private fun computeEnabledSegmentIndices(
        conditions: List<TutorialSegmentCondition>,
        session: TutorialSessionSnapshot,
        fallbackIndex: Int? = null,
    ): List<Int> {
        val enabled = conditions.indices.filter { conditions[it].isEnabled(session) }
        if (enabled.isNotEmpty()) {
            return enabled
        }
        return if (fallbackIndex != null && fallbackIndex in conditions.indices) {
            listOf(fallbackIndex)
        } else {
            emptyList()
        }
    }
}
