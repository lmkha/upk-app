package com.example.upk.ui.app

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.core.ui.brand.BrandIconVariant
import org.junit.Assert.assertEquals
import org.junit.Test

class BrandIconVariantMapperTest {

    @Test
    fun `each AppIconVariant maps to matching BrandIconVariant`() {
        assertEquals(BrandIconVariant.DEFAULT, AppIconVariant.DEFAULT.toBrandIconVariant())
        assertEquals(BrandIconVariant.CHRISTMAS, AppIconVariant.CHRISTMAS.toBrandIconVariant())
        assertEquals(
            BrandIconVariant.LUNAR_NEW_YEAR,
            AppIconVariant.LUNAR_NEW_YEAR.toBrandIconVariant(),
        )
        assertEquals(
            BrandIconVariant.LUNAR_NEW_YEAR_ALT,
            AppIconVariant.LUNAR_NEW_YEAR_ALT.toBrandIconVariant(),
        )
    }
}
