package com.example.upk.appicon.data.repository

import com.example.upk.appicon.data.FakeRemoteConfigProvider
import com.example.upk.appicon.domain.models.AppIconVariant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AppIconConfigRepositoryImplTest {

    private lateinit var remoteConfigProvider: FakeRemoteConfigProvider
    private lateinit var repository: AppIconConfigRepositoryImpl

    @Before
    fun setUp() {
        remoteConfigProvider = FakeRemoteConfigProvider()
        repository = AppIconConfigRepositoryImpl(remoteConfigProvider)
    }

    @Test
    fun `refreshAndGetDesiredIcon fetches remote config before reading app_icon_variant`() = runBlocking {
        remoteConfigProvider.stringValues["app_icon_variant"] = "christmas"

        repository.refreshAndGetDesiredIcon()

        assertEquals(1, remoteConfigProvider.fetchCallCount)
        assertEquals(
            listOf("fetchAndActivate", "getString:app_icon_variant"),
            remoteConfigProvider.callOrder,
        )
    }

    @Test
    fun `refreshAndGetDesiredIcon maps seasonal remote values to domain variants`() = runBlocking {
        remoteConfigProvider.stringValues["app_icon_variant"] = "christmas"
        val christmasResult = repository.refreshAndGetDesiredIcon()

        remoteConfigProvider.stringValues["app_icon_variant"] = "lunar_new_year"
        val lunarNewYearResult = repository.refreshAndGetDesiredIcon()

        remoteConfigProvider.stringValues["app_icon_variant"] = "lunar_new_year_alt"
        val lunarNewYearAltResult = repository.refreshAndGetDesiredIcon()

        assertEquals(AppIconVariant.CHRISTMAS, christmasResult)
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR, lunarNewYearResult)
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, lunarNewYearAltResult)
    }

    @Test
    fun `refreshAndGetDesiredIcon falls back to DEFAULT for unknown or blank values`() = runBlocking {
        remoteConfigProvider.stringValues["app_icon_variant"] = "halloween"
        val unknownResult = repository.refreshAndGetDesiredIcon()

        remoteConfigProvider.stringValues["app_icon_variant"] = "   "
        val blankResult = repository.refreshAndGetDesiredIcon()

        assertEquals(AppIconVariant.DEFAULT, unknownResult)
        assertEquals(AppIconVariant.DEFAULT, blankResult)
    }

    @Test
    fun `refreshAndGetDesiredIcon still reads cached value when fetchAndActivate returns false`() = runBlocking {
        remoteConfigProvider.fetchResult = false
        remoteConfigProvider.stringValues["app_icon_variant"] = "lunar_new_year"

        val result = repository.refreshAndGetDesiredIcon()

        assertEquals(AppIconVariant.LUNAR_NEW_YEAR, result)
    }

    @Test
    fun `refreshAndGetDesiredIcon passes default remote value as fallback key default`() = runBlocking {
        val result = repository.refreshAndGetDesiredIcon()

        assertEquals(AppIconVariant.DEFAULT, result)
        assertEquals("app_icon_variant", remoteConfigProvider.lastRequestedStringKey)
        assertEquals("default", remoteConfigProvider.lastRequestedStringDefault)
    }
}
