package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconConfigRepository
import javax.inject.Inject

class GetDesiredAppIconUseCase @Inject constructor(
    private val repository: AppIconConfigRepository,
) {
    suspend operator fun invoke(): AppIconVariant = repository.refreshAndGetDesiredIcon()
}
