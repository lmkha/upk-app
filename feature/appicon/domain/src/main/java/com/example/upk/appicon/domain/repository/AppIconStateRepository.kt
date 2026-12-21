package com.example.upk.appicon.domain.repository

import com.example.upk.appicon.domain.models.AppIconVariant
import kotlinx.coroutines.flow.Flow

interface AppIconStateRepository {
    fun observeCurrentIcon(): Flow<AppIconVariant>
}
