package com.example.upk.tutorial.data.local.datasource

import androidx.datastore.core.DataStore
import com.example.upk.tutorial.data.TutorialPreferences
import com.example.upk.tutorial.data.copy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TutorialLocalDataSourceImpl @Inject constructor(
    private val tutorialDataStore: DataStore<TutorialPreferences>,
) : TutorialLocalDataSource {

    override fun observeCompletedVersion(flowKey: String): Flow<Int> {
        return tutorialDataStore.data.map { preferences ->
            preferences.completedVersionsMap[flowKey] ?: 0
        }
    }

    override suspend fun setCompletedVersion(flowKey: String, version: Int) {
        tutorialDataStore.updateData { currentPreferences ->
            currentPreferences.copy {
                completedVersions.put(flowKey, version)
            }
        }
    }

    override suspend fun removeCompletedVersion(flowKey: String) {
        tutorialDataStore.updateData { currentPreferences ->
            currentPreferences.copy {
                completedVersions.remove(flowKey)
            }
        }
    }

    override suspend fun clearCompletedVersions() {
        tutorialDataStore.updateData { currentPreferences ->
            currentPreferences.copy {
                completedVersions.clear()
            }
        }
    }
}
