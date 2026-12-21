package com.example.upk.appicon

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.appicon.domain.usecases.ApplyAppIconUseCase
import com.example.upk.appicon.domain.usecases.GetActiveAppIconUseCase
import com.example.upk.appicon.domain.usecases.GetDesiredAppIconUseCase
import com.example.upk.core.analytics.AppAnalyticsEvent
import com.example.upk.ui.app.FakeAnalyticsTracker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppIconSyncCoordinatorTest {

    private class FakeLifecycleOwner : LifecycleOwner {
        override val lifecycle: Lifecycle = object : Lifecycle() {
            override val currentState: State = State.RESUMED

            override fun addObserver(observer: LifecycleObserver) = Unit

            override fun removeObserver(observer: LifecycleObserver) = Unit
        }
    }

    private fun createCoordinator(
        scope: CoroutineScope,
        repository: FakeAppIconConfigRepository = FakeAppIconConfigRepository(),
        switcher: FakeAppIconSwitcher = FakeAppIconSwitcher(),
        analyticsTracker: FakeAnalyticsTracker = FakeAnalyticsTracker(),
        crashReporter: FakeCrashReporter = FakeCrashReporter(),
    ): AppIconSyncCoordinator = AppIconSyncCoordinator(
        getActiveAppIconUseCase = GetActiveAppIconUseCase(switcher),
        getDesiredAppIconUseCase = GetDesiredAppIconUseCase(repository),
        applyAppIconUseCase = ApplyAppIconUseCase(switcher),
        analyticsTracker = analyticsTracker,
        crashReporter = crashReporter,
        applicationScope = scope,
    )

    // ---------- foreground fetch ----------

    @Test
    fun `onStart fetches desired icon without switching while in foreground`() = runTest(UnconfinedTestDispatcher()) {
        val repository = FakeAppIconConfigRepository().apply {
            desiredIcon = AppIconVariant.CHRISTMAS
        }
        val switcher = FakeAppIconSwitcher()
        val analyticsTracker = FakeAnalyticsTracker()
        val crashReporter = FakeCrashReporter()
        val coordinator = createCoordinator(
            scope = this,
            repository = repository,
            switcher = switcher,
            analyticsTracker = analyticsTracker,
            crashReporter = crashReporter,
        )

        coordinator.onStart(FakeLifecycleOwner())

        assertEquals(1, repository.refreshCallCount)
        assertEquals(0, switcher.setActiveIconCallCount)
        assertEquals(AppIconVariant.DEFAULT, switcher.currentIcon)
        assertEquals(0, analyticsTracker.logEventCallCount)
        assertEquals(emptyMap<String, String>(), crashReporter.customKeys)
    }

    @Test
    fun `onStart cancels previous in-flight fetch before starting a new one`() = runTest(UnconfinedTestDispatcher()) {
        val firstFetchGate = CompletableDeferred<Unit>()
        val repository = FakeAppIconConfigRepository().apply {
            desiredIcon = AppIconVariant.CHRISTMAS
            refreshGate = firstFetchGate
        }
        val switcher = FakeAppIconSwitcher()
        val crashReporter = FakeCrashReporter()
        val owner = FakeLifecycleOwner()
        val coordinator = createCoordinator(
            scope = this,
            repository = repository,
            switcher = switcher,
            crashReporter = crashReporter,
        )

        coordinator.onStart(owner)
        repository.refreshGate = null
        repository.desiredIcon = AppIconVariant.LUNAR_NEW_YEAR
        coordinator.onStart(owner)
        coordinator.onStop(owner)

        assertEquals(2, repository.refreshCallCount)
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR, switcher.currentIcon)
        assertEquals(emptyList<Throwable>(), crashReporter.recordedExceptions)
    }

    // ---------- background apply ----------

    @Test
    fun `onStop applies pending icon switch logs analytics and sets crashlytics custom key`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeAppIconConfigRepository().apply {
                desiredIcon = AppIconVariant.CHRISTMAS
            }
            val switcher = FakeAppIconSwitcher()
            val analyticsTracker = FakeAnalyticsTracker()
            val crashReporter = FakeCrashReporter()
            val owner = FakeLifecycleOwner()
            val coordinator = createCoordinator(
                scope = this,
                repository = repository,
                switcher = switcher,
                analyticsTracker = analyticsTracker,
                crashReporter = crashReporter,
            )

            coordinator.onStart(owner)
            coordinator.onStop(owner)

            assertEquals(AppIconVariant.CHRISTMAS, switcher.currentIcon)
            assertEquals(1, analyticsTracker.logEventCallCount)
            assertEquals(
                AppAnalyticsEvent.AppIconChanged(
                    fromVariant = "default",
                    toVariant = "christmas",
                ),
                analyticsTracker.lastLoggedEvent,
            )
            assertEquals(
                mapOf(AppIconSyncCoordinator.KEY_APP_ICON_VARIANT to "christmas"),
                crashReporter.customKeys,
            )
        }

    @Test
    fun `onStop clears pending variant so a second onStop is a no-op`() = runTest(UnconfinedTestDispatcher()) {
        val repository = FakeAppIconConfigRepository().apply {
            desiredIcon = AppIconVariant.CHRISTMAS
        }
        val switcher = FakeAppIconSwitcher()
        val owner = FakeLifecycleOwner()
        val coordinator = createCoordinator(
            scope = this,
            repository = repository,
            switcher = switcher,
        )

        coordinator.onStart(owner)
        coordinator.onStop(owner)
        coordinator.onStop(owner)

        assertEquals(1, switcher.setActiveIconCallCount)
    }

    @Test
    fun `onStop does not log analytics or set custom key when icon is already active`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeAppIconConfigRepository().apply {
                desiredIcon = AppIconVariant.CHRISTMAS
            }
            val switcher = FakeAppIconSwitcher().apply {
                currentIcon = AppIconVariant.CHRISTMAS
            }
            val analyticsTracker = FakeAnalyticsTracker()
            val crashReporter = FakeCrashReporter()
            val owner = FakeLifecycleOwner()
            val coordinator = createCoordinator(
                scope = this,
                repository = repository,
                switcher = switcher,
                analyticsTracker = analyticsTracker,
                crashReporter = crashReporter,
            )

            coordinator.onStart(owner)
            coordinator.onStop(owner)

            assertEquals(1, switcher.setActiveIconCallCount)
            assertEquals(0, analyticsTracker.logEventCallCount)
            assertNull(analyticsTracker.lastLoggedEvent)
            assertEquals(emptyMap<String, String>(), crashReporter.customKeys)
        }

    @Test
    fun `onStop does nothing when no pending variant was fetched`() = runTest(UnconfinedTestDispatcher()) {
        val switcher = FakeAppIconSwitcher()
        val analyticsTracker = FakeAnalyticsTracker()
        val crashReporter = FakeCrashReporter()
        val coordinator = createCoordinator(
            scope = this,
            switcher = switcher,
            analyticsTracker = analyticsTracker,
            crashReporter = crashReporter,
        )

        coordinator.onStop(FakeLifecycleOwner())

        assertEquals(0, switcher.setActiveIconCallCount)
        assertEquals(0, analyticsTracker.logEventCallCount)
        assertEquals(emptyMap<String, String>(), crashReporter.customKeys)
    }

    // ---------- error handling ----------

    @Test
    fun `fetch exception on start is reported as non-fatal`() = runTest(UnconfinedTestDispatcher()) {
        val error = IllegalStateException("remote config unavailable")
        val repository = FakeAppIconConfigRepository().apply {
            refreshError = error
        }
        val switcher = FakeAppIconSwitcher()
        val crashReporter = FakeCrashReporter()
        val owner = FakeLifecycleOwner()
        val coordinator = createCoordinator(
            scope = this,
            repository = repository,
            switcher = switcher,
            crashReporter = crashReporter,
        )

        coordinator.onStart(owner)
        coordinator.onStop(owner)

        assertEquals(listOf(error), crashReporter.recordedExceptions)
        assertEquals(0, switcher.setActiveIconCallCount)
    }

    @Test
    fun `switcher exception on stop is reported as non-fatal and preserves pending variant`() =
        runTest(UnconfinedTestDispatcher()) {
            val error = SecurityException("cannot toggle component")
            val repository = FakeAppIconConfigRepository().apply {
                desiredIcon = AppIconVariant.LUNAR_NEW_YEAR_ALT
            }
            val switcher = FakeAppIconSwitcher().apply {
                setActiveIconError = error
            }
            val analyticsTracker = FakeAnalyticsTracker()
            val crashReporter = FakeCrashReporter()
            val owner = FakeLifecycleOwner()
            val coordinator = createCoordinator(
                scope = this,
                repository = repository,
                switcher = switcher,
                analyticsTracker = analyticsTracker,
                crashReporter = crashReporter,
            )

            coordinator.onStart(owner)
            coordinator.onStop(owner)

            assertEquals(listOf(error), crashReporter.recordedExceptions)
            assertEquals(0, analyticsTracker.logEventCallCount)
            assertEquals(emptyMap<String, String>(), crashReporter.customKeys)
            assertEquals(AppIconVariant.DEFAULT, switcher.currentIcon)

            switcher.setActiveIconError = null
            coordinator.onStop(owner)

            assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, switcher.currentIcon)
            assertEquals(1, analyticsTracker.logEventCallCount)
            assertEquals(
                mapOf(AppIconSyncCoordinator.KEY_APP_ICON_VARIANT to "lunar_new_year_alt"),
                crashReporter.customKeys,
            )
        }

    // ---------- observed in-app icon state ----------

    @Test
    fun `initial observed icon reflects currently active launcher icon`() =
        runTest(UnconfinedTestDispatcher()) {
            val switcher = FakeAppIconSwitcher().apply {
                currentIcon = AppIconVariant.CHRISTMAS
            }
            val coordinator = createCoordinator(
                scope = this,
                switcher = switcher,
            )

            val observed = coordinator.observeCurrentIcon().first()

            assertEquals(AppIconVariant.CHRISTMAS, observed)
        }

    @Test
    fun `init exception reading active icon falls back to DEFAULT and records non-fatal`() =
        runTest(UnconfinedTestDispatcher()) {
            val error = SecurityException("cannot read component setting")
            val switcher = FakeAppIconSwitcher().apply {
                getActiveIconError = error
            }
            val crashReporter = FakeCrashReporter()
            val coordinator = createCoordinator(
                scope = this,
                switcher = switcher,
                crashReporter = crashReporter,
            )

            val observed = coordinator.observeCurrentIcon().first()

            assertEquals(AppIconVariant.DEFAULT, observed)
            assertEquals(listOf(error), crashReporter.recordedExceptions)
        }

    @Test
    fun `onStart updates observed icon immediately while keeping launcher switch deferred`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeAppIconConfigRepository().apply {
                desiredIcon = AppIconVariant.LUNAR_NEW_YEAR
            }
            val switcher = FakeAppIconSwitcher()
            val coordinator = createCoordinator(
                scope = this,
                repository = repository,
                switcher = switcher,
            )

            coordinator.onStart(FakeLifecycleOwner())

            assertEquals(AppIconVariant.LUNAR_NEW_YEAR, coordinator.observeCurrentIcon().first())
            assertEquals(AppIconVariant.DEFAULT, switcher.currentIcon)
            assertEquals(0, switcher.setActiveIconCallCount)
        }

    @Test
    fun `fetch exception on start keeps previous observed icon unchanged`() =
        runTest(UnconfinedTestDispatcher()) {
            val error = IllegalStateException("remote config unavailable")
            val repository = FakeAppIconConfigRepository().apply {
                refreshError = error
            }
            val switcher = FakeAppIconSwitcher().apply {
                currentIcon = AppIconVariant.CHRISTMAS
            }
            val crashReporter = FakeCrashReporter()
            val coordinator = createCoordinator(
                scope = this,
                repository = repository,
                switcher = switcher,
                crashReporter = crashReporter,
            )

            coordinator.onStart(FakeLifecycleOwner())

            assertEquals(AppIconVariant.CHRISTMAS, coordinator.observeCurrentIcon().first())
            assertEquals(listOf(error), crashReporter.recordedExceptions)
        }
}
