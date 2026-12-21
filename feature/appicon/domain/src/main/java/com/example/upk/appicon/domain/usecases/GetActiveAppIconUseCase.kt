package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconSwitcher
import javax.inject.Inject

class GetActiveAppIconUseCase @Inject constructor(
    private val appIconSwitcher: AppIconSwitcher,
) {
    operator fun invoke(): AppIconVariant = appIconSwitcher.getActiveIcon()
}
