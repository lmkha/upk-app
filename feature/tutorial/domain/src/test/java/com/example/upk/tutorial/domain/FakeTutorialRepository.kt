package com.example.upk.tutorial.domain

import com.example.upk.tutorial.domain.repository.TutorialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeTutorialRepository(
    initialVersions: Map<String, Int> = emptyMap(),
) : TutorialRepository {

    private val completedVersions = MutableStateFlow(initialVersions)

    var markCompletedCallCount: Int = 0
        private set
    var lastMarkedFlowKey: String? = null
        private set
    var lastMarkedVersion: Int? = null
        private set
    var resetFlowCallCount: Int = 0
        private set
    var lastResetFlowKey: String? = null
        private set
    var resetAllCallCount: Int = 0
        private set

    override fun observeCompletedVersion(flowKey: String): Flow<Int> =
        completedVersions.map { versions -> versions[flowKey] ?: 0 }

    override suspend fun markCompleted(flowKey: String, version: Int) {
        markCompletedCallCount++
        lastMarkedFlowKey = flowKey
        lastMarkedVersion = version
        completedVersions.update { it + (flowKey to version) }
    }

    override suspend fun resetFlow(flowKey: String) {
        resetFlowCallCount++
        lastResetFlowKey = flowKey
        completedVersions.update { it - flowKey }
    }

    override suspend fun resetAll() {
        resetAllCallCount++
        completedVersions.value = emptyMap()
    }

    fun setCompletedVersion(flowKey: String, version: Int) {
        completedVersions.update { it + (flowKey to version) }
    }
}
