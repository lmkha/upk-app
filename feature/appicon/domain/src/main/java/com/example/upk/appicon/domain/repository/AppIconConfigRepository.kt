package com.example.upk.appicon.domain.repository

import com.example.upk.appicon.domain.models.AppIconVariant

interface AppIconConfigRepository {
    suspend fun refreshAndGetDesiredIcon(): AppIconVariant
}
