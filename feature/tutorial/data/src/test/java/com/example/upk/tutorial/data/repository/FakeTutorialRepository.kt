package com.example.upk.tutorial.data.repository

import com.example.upk.tutorial.domain.repository.TutorialRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeTutorialRepository(
    initialVersions: Map<String, Int> = emptyMap(),
) : TutorialRepository {

    private val completedVersions = MutableStateFlow(initialVersions)

    var observeError: Throwable? = null
    var markCompletedError: Throwable? = null
    var markCompletedGate: CompletableDeferred<Unit>? = null

    var markCompletedCallCount: Int = 0
        private set
    var lastMarkedFlowKey: String? = null
        private set
    var lastMarkedVersion: Int? = null
        private set

    override fun observeCompletedVersion(flowKey: String): Flow<Int> {
        observeError?.let { error ->
            return flow { throw error }
        }
        return completedVersions.map { versions -> versions[flowKey] ?: 0 }
    }

    override suspend fun markCompleted(flowKey: String, version: Int) {
        markCompletedCallCount++
        lastMarkedFlowKey = flowKey
        lastMarkedVersion = version
        markCompletedGate?.await()
        markCompletedError?.let { throw it }
        completedVersions.update { it + (flowKey to version) }
    }

    override suspend fun resetFlow(flowKey: String) {
        completedVersions.update { it - flowKey }
    }

    override suspend fun resetAll() {
        completedVersions.value = emptyMap()
    }
}
