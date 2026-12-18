package com.example.upk.appicon.domain.models

import org.junit.Assert.assertEquals
import org.junit.Test

class AppIconVariantTest {

    // ---------- fromRemoteValue ----------

    @Test
    fun `fromRemoteValue maps exact remote values to variants`() {
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("default"))
        assertEquals(AppIconVariant.CHRISTMAS, AppIconVariant.fromRemoteValue("christmas"))
        assertEquals(AppIconVariant.NEW_YEAR, AppIconVariant.fromRemoteValue("new_year"))
    }

    @Test
    fun `fromRemoteValue trims whitespace and ignores case`() {
        assertEquals(AppIconVariant.CHRISTMAS, AppIconVariant.fromRemoteValue("  Christmas "))
        assertEquals(AppIconVariant.NEW_YEAR, AppIconVariant.fromRemoteValue("NEW_YEAR\n"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("\tDeFaUlT"))
    }

    @Test
    fun `fromRemoteValue falls back to DEFAULT for null blank or unknown values`() {
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue(null))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue(""))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("   "))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromRemoteValue("halloween"))
    }
}
