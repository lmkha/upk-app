package com.example.upk.home.ui.tutorial.opensettings

import com.example.upk.core.domain.tutorial.TutorialFlowController
import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeTutorialFlowController(
    initialSnapshot: TutorialSegmentSnapshot = TutorialSegmentSnapshot.Inactive,
) : TutorialFlowController {

    private val snapshot = MutableStateFlow(initialSnapshot)
    private val _session = MutableStateFlow(
        (initialSnapshot as? TutorialSegmentSnapshot.Active)?.session
            ?: TutorialSessionSnapshot.Empty,
    )

    val observedSegmentIds = mutableListOf<TutorialSegmentId>()
    val nextIds = mutableListOf<TutorialSegmentId>()
    val previousIds = mutableListOf<TutorialSegmentId>()
    val skipIds = mutableListOf<TutorialSegmentId>()
    val exitFinishedIds = mutableListOf<TutorialSegmentId>()

    fun emitSnapshot(newSnapshot: TutorialSegmentSnapshot) {
        snapshot.value = newSnapshot
        if (newSnapshot is TutorialSegmentSnapshot.Active) {
            _session.value = newSnapshot.session
        }
    }

    override fun observeSegment(segmentId: TutorialSegmentId): Flow<TutorialSegmentSnapshot> {
        observedSegmentIds += segmentId
        return snapshot.asStateFlow()
    }

    override fun next(segmentId: TutorialSegmentId) {
        nextIds += segmentId
    }

    override fun previous(segmentId: TutorialSegmentId) {
        previousIds += segmentId
    }

    override fun skip(segmentId: TutorialSegmentId) {
        skipIds += segmentId
    }

    override fun onExitAnimationFinished(segmentId: TutorialSegmentId) {
        exitFinishedIds += segmentId
    }

    override fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    ) {
        val updated = _session.value.withValue(key, value)
        _session.value = updated
        val current = snapshot.value
        if (current is TutorialSegmentSnapshot.Active) {
            snapshot.value = current.copy(session = updated)
        }
    }

    override fun clearSession(key: TutorialSessionKey<*>) {
        val updated = _session.value.withoutValue(key)
        _session.value = updated
        val current = snapshot.value
        if (current is TutorialSegmentSnapshot.Active) {
            snapshot.value = current.copy(session = updated)
        }
    }
}
