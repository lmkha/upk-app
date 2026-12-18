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
        switcher.currentIcon = AppIconVariant.NEW_YEAR_GOAT

        val result = applyAppIcon(AppIconVariant.NEW_YEAR_GOAT)

        assertEquals(
            AppIconSwitchResult(
                previousVariant = AppIconVariant.NEW_YEAR_GOAT,
                activeVariant = AppIconVariant.NEW_YEAR_GOAT,
                changed = false,
            ),
            result,
        )
    }

    @Test
    fun `invoke delegates target variant to switcher exactly once`() {
        applyAppIcon(AppIconVariant.NEW_YEAR_SHEEP)

        assertEquals(1, switcher.setActiveIconCallCount)
        assertEquals(AppIconVariant.NEW_YEAR_SHEEP, switcher.lastRequestedVariant)
    }
}
