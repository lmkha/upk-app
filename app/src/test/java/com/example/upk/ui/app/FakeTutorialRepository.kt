package com.example.upk.ui.app

import com.example.upk.tutorial.domain.repository.TutorialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeTutorialRepository(
    initialVersions: Map<String, Int> = emptyMap(),
) : TutorialRepository {

    private val versions = MutableStateFlow(initialVersions)

    var markCompletedCallCount: Int = 0
        private set
    var resetFlowCallCount: Int = 0
        private set

    override fun observeCompletedVersion(flowKey: String): Flow<Int> =
        versions.map { map -> map[flowKey] ?: 0 }

    override suspend fun markCompleted(flowKey: String, version: Int) {
        markCompletedCallCount++
        versions.update { it + (flowKey to version) }
    }

    override suspend fun resetFlow(flowKey: String) {
        resetFlowCallCount++
        versions.update { it - flowKey }
    }

    override suspend fun resetAll() {
        versions.value = emptyMap()
    }

    fun completedVersion(flowKey: String): Int = versions.value[flowKey] ?: 0
}
