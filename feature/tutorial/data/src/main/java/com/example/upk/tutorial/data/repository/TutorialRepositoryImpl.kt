package com.example.upk.tutorial.data.repository

import com.example.upk.tutorial.data.local.datasource.TutorialLocalDataSource
import com.example.upk.tutorial.domain.repository.TutorialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

class TutorialRepositoryImpl @Inject constructor(
    private val localDataSource: TutorialLocalDataSource,
) : TutorialRepository {

    override fun observeCompletedVersion(flowKey: String): Flow<Int> {
        return localDataSource.observeCompletedVersion(flowKey.trim())
            .distinctUntilChanged()
    }

    override suspend fun markCompleted(flowKey: String, version: Int) {
        val normalizedKey = flowKey.trim()
        require(normalizedKey.isNotEmpty()) { "Tutorial flowKey must not be blank." }
        localDataSource.setCompletedVersion(normalizedKey, version)
    }

    override suspend fun resetFlow(flowKey: String) {
        val normalizedKey = flowKey.trim()
        if (normalizedKey.isEmpty()) return
        localDataSource.removeCompletedVersion(normalizedKey)
    }

    override suspend fun resetAll() {
        localDataSource.clearCompletedVersions()
    }
}
