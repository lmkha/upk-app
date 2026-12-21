package com.example.upk.appicon.domain.models

import org.junit.Assert.assertEquals
import org.junit.Test

class AppIconVariantTest {

    // ---------- fromRemoteValue ----------

    @Test
    fun `fromRemoteValue maps exact remote values to variants`() {
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("default"))
        assertEquals(AppIconVariant.CHRISTMAS, AppIconVariant.fromRemoteValue("christmas"))
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR, AppIconVariant.fromRemoteValue("lunar_new_year"))
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, AppIconVariant.fromRemoteValue("lunar_new_year_alt"))
    }

    @Test
    fun `fromRemoteValue trims whitespace and ignores case`() {
        assertEquals(AppIconVariant.CHRISTMAS, AppIconVariant.fromRemoteValue("  Christmas "))
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR, AppIconVariant.fromRemoteValue("LUNAR_NEW_YEAR\n"))
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, AppIconVariant.fromRemoteValue(" Lunar_New_Year_Alt "))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("\tDeFaUlT"))
    }

    @Test
    fun `fromRemoteValue falls back to DEFAULT for null blank or unknown values`() {
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue(null))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue(""))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("   "))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("new_year"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("new_year_goat"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("new_year_sheep"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("halloween"))
    }
}
