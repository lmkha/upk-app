package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconStateRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAppIconUseCase @Inject constructor(
    private val repository: AppIconStateRepository,
) {
    operator fun invoke(): Flow<AppIconVariant> = repository.observeCurrentIcon()
}
