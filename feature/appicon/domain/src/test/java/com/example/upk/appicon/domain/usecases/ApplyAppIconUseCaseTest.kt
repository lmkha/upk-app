package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.FakeAppIconSwitcher
import com.example.upk.appicon.domain.models.AppIconSwitchResult
import com.example.upk.appicon.domain.models.AppIconVariant
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ApplyAppIconUseCaseTest {

    private lateinit var switcher: FakeAppIconSwitcher
    private lateinit var applyAppIcon: ApplyAppIconUseCase

    @Before
    fun setUp() {
        switcher = FakeAppIconSwitcher()
        applyAppIcon = ApplyAppIconUseCase(switcher)
    }

    @Test
    fun `invoke switches icon and reports changed when target differs from active`() {
        switcher.currentIcon = AppIconVariant.DEFAULT

        val result = applyAppIcon(AppIconVariant.CHRISTMAS)

        assertEquals(
            AppIconSwitchResult(
                previousVariant = AppIconVariant.DEFAULT,
                activeVariant = AppIconVariant.CHRISTMAS,
                changed = true,
            ),
            result,
        )
        assertEquals(AppIconVariant.CHRISTMAS, switcher.currentIcon)
    }

    @Test
    fun `invoke reports unchanged when target matches active icon`() {
        switcher.currentIcon = AppIconVariant.LUNAR_NEW_YEAR

        val result = applyAppIcon(AppIconVariant.LUNAR_NEW_YEAR)

        assertEquals(
            AppIconSwitchResult(
                previousVariant = AppIconVariant.LUNAR_NEW_YEAR,
                activeVariant = AppIconVariant.LUNAR_NEW_YEAR,
                changed = false,
            ),
            result,
        )
    }

    @Test
    fun `invoke delegates target variant to switcher exactly once`() {
        applyAppIcon(AppIconVariant.LUNAR_NEW_YEAR_ALT)

        assertEquals(1, switcher.setActiveIconCallCount)
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, switcher.lastRequestedVariant)
    }
}
