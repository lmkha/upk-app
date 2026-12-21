package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.models.AppIconSwitchResult
import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.repository.AppIconSwitcher
import javax.inject.Inject

class ApplyAppIconUseCase @Inject constructor(
    private val appIconSwitcher: AppIconSwitcher,
) {
    operator fun invoke(target: AppIconVariant): AppIconSwitchResult {
        val previous = appIconSwitcher.getActiveIcon()
        val changed = appIconSwitcher.setActiveIcon(target)
        return AppIconSwitchResult(
            previousVariant = previous,
            activeVariant = target,
            changed = changed,
        )
    }
}
