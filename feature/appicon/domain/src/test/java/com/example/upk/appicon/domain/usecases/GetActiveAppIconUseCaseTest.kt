package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.FakeAppIconSwitcher
import com.example.upk.appicon.domain.models.AppIconVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class GetActiveAppIconUseCaseTest {

    private lateinit var switcher: FakeAppIconSwitcher
    private lateinit var getActiveAppIcon: GetActiveAppIconUseCase

    @Before
    fun setUp() {
        switcher = FakeAppIconSwitcher()
        getActiveAppIcon = GetActiveAppIconUseCase(switcher)
    }

    @Test
    fun `invoke returns active icon from switcher`() {
        switcher.currentIcon = AppIconVariant.LUNAR_NEW_YEAR

        val result = getActiveAppIcon()

        assertEquals(AppIconVariant.LUNAR_NEW_YEAR, result)
    }

    @Test
    fun `invoke calls switcher exactly once`() {
        getActiveAppIcon()

        assertEquals(1, switcher.getActiveIconCallCount)
    }

    @Test
    fun `invoke propagates exception from switcher`() {
        val error = IllegalStateException("package manager unavailable")
        switcher.getActiveIconError = error

        try {
            getActiveAppIcon()
            fail("Expected exception to be propagated")
        } catch (thrown: IllegalStateException) {
            assertSame(error, thrown)
        }
    }
}
