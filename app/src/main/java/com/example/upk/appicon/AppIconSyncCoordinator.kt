package com.example.upk.appicon

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.usecases.ApplyAppIconUseCase
import com.example.upk.appicon.domain.usecases.GetDesiredAppIconUseCase
import com.example.upk.core.analytics.AnalyticsTracker
import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.core.common.ApplicationScope
import com.example.upk.core.crashlytics.CrashReporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppIconSyncCoordinator @Inject constructor(
    private val getDesiredAppIconUseCase: GetDesiredAppIconUseCase,
    private val applyAppIconUseCase: ApplyAppIconUseCase,
    private val analyticsTracker: AnalyticsTracker,
    private val crashReporter: CrashReporter,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : DefaultLifecycleObserver {

    @Volatile
    private var pendingVariant: AppIconVariant? = null

    private var fetchJob: Job? = null

    override fun onStart(owner: LifecycleOwner) {
        fetchJob?.cancel()
        fetchJob = applicationScope.launch {
            try {
                pendingVariant = getDesiredAppIconUseCase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashReporter.recordNonFatal(e)
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        val target = pendingVariant ?: return
        try {
            val result = applyAppIconUseCase(target)
            pendingVariant = null
            if (result.changed) {
                analyticsTracker.logEvent(
                    AppAnalyticsEvent.AppIconChanged(
                        fromVariant = result.previousVariant.remoteValue,
                        toVariant = result.activeVariant.remoteValue,
                    ),
                )
                crashReporter.setCustomKey(KEY_APP_ICON_VARIANT, result.activeVariant.remoteValue)
            }
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e)
        }
    }

    internal companion object {
        const val KEY_APP_ICON_VARIANT = "app_icon_variant"
    }
}
