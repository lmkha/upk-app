package com.example.upk.tutorial.data.local.datasource

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeTutorialLocalDataSource(
    initialVersions: Map<String, Int> = emptyMap(),
) : TutorialLocalDataSource {

    private val versions = MutableStateFlow(initialVersions)

    var setCallCount: Int = 0
        private set
    var lastSetFlowKey: String? = null
        private set
    var lastSetVersion: Int? = null
        private set
    var removeCallCount: Int = 0
        private set
    var lastRemovedFlowKey: String? = null
        private set
    var clearCallCount: Int = 0
        private set

    override fun observeCompletedVersion(flowKey: String): Flow<Int> =
        versions.map { map -> map[flowKey] ?: 0 }

    override suspend fun setCompletedVersion(flowKey: String, version: Int) {
        setCallCount++
        lastSetFlowKey = flowKey
        lastSetVersion = version
        versions.update { it + (flowKey to version) }
    }

    override suspend fun removeCompletedVersion(flowKey: String) {
        removeCallCount++
        lastRemovedFlowKey = flowKey
        versions.update { it - flowKey }
    }

    override suspend fun clearCompletedVersions() {
        clearCallCount++
        versions.value = emptyMap()
    }
}
