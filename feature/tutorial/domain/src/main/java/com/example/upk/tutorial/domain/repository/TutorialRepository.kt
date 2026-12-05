package com.example.upk.tutorial.domain.repository

import kotlinx.coroutines.flow.Flow

interface TutorialRepository {
    fun observeCompletedVersion(flowKey: String): Flow<Int>
    suspend fun markCompleted(flowKey: String, version: Int)
    suspend fun resetFlow(flowKey: String)
    suspend fun resetAll()
}
