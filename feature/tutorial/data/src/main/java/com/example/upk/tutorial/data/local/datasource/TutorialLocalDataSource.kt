package com.example.upk.tutorial.data.local.datasource

import kotlinx.coroutines.flow.Flow

interface TutorialLocalDataSource {
    fun observeCompletedVersion(flowKey: String): Flow<Int>
    suspend fun setCompletedVersion(flowKey: String, version: Int)
    suspend fun removeCompletedVersion(flowKey: String)
    suspend fun clearCompletedVersions()
}
