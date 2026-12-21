package com.example.upk.appicon

import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_CHRISTMAS
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_DEFAULT
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_LUNAR_NEW_YEAR
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_LUNAR_NEW_YEAR_ALT
import com.example.upk.appicon.domain.models.AppIconVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageManagerAppIconSwitcherTest {

    // ---------- getActiveIcon ----------

    @Test
    fun `returns DEFAULT on fresh install state`() {
        val gateway = FakeComponentStateGateway()
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val activeIcon = switcher.getActiveIcon()

        assertEquals(AppIconVariant.DEFAULT, activeIcon)
    }

    @Test
    fun `returns explicitly enabled seasonal variant`() {
        val gateway = FakeComponentStateGateway().apply {
            setInitialState(ALIAS_DEFAULT, ComponentState.DISABLED)
            setInitialState(ALIAS_CHRISTMAS, ComponentState.ENABLED)
        }
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val activeIcon = switcher.getActiveIcon()

        assertEquals(AppIconVariant.CHRISTMAS, activeIcon)
    }

    @Test
    fun `falls back to DEFAULT when all aliases are disabled`() {
        val gateway = FakeComponentStateGateway().apply {
            setInitialState(ALIAS_DEFAULT, ComponentState.DISABLED)
            setInitialState(ALIAS_CHRISTMAS, ComponentState.DISABLED)
            setInitialState(ALIAS_LUNAR_NEW_YEAR, ComponentState.DISABLED)
            setInitialState(ALIAS_LUNAR_NEW_YEAR_ALT, ComponentState.DISABLED)
        }
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val activeIcon = switcher.getActiveIcon()

        assertEquals(AppIconVariant.DEFAULT, activeIcon)
    }

    // ---------- setActiveIcon ----------

    @Test
    fun `enables target alias before disabling others`() {
        val gateway = FakeComponentStateGateway()
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val changed = switcher.setActiveIcon(AppIconVariant.CHRISTMAS)

        assertTrue(changed)
        assertEquals(
            listOf(
                ALIAS_CHRISTMAS to true,
                ALIAS_DEFAULT to false,
            ),
            gateway.setCalls,
        )
        assertEquals(AppIconVariant.CHRISTMAS, switcher.getActiveIcon())
    }

    @Test
    fun `switches between seasonal variants enabling target first`() {
        val gateway = FakeComponentStateGateway().apply {
            setInitialState(ALIAS_DEFAULT, ComponentState.DISABLED)
            setInitialState(ALIAS_LUNAR_NEW_YEAR, ComponentState.ENABLED)
        }
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val changed = switcher.setActiveIcon(AppIconVariant.LUNAR_NEW_YEAR_ALT)

        assertTrue(changed)
        assertEquals(
            listOf(
                ALIAS_LUNAR_NEW_YEAR_ALT to true,
                ALIAS_LUNAR_NEW_YEAR to false,
            ),
            gateway.setCalls,
        )
        assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, switcher.getActiveIcon())
    }

    @Test
    fun `returns false and performs no writes when DEFAULT is already active`() {
        val gateway = FakeComponentStateGateway()
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val changed = switcher.setActiveIcon(AppIconVariant.DEFAULT)

        assertFalse(changed)
        assertEquals(emptyList<Pair<String, Boolean>>(), gateway.setCalls)
    }

    @Test
    fun `returns false and performs no writes when seasonal variant is already active`() {
        val gateway = FakeComponentStateGateway().apply {
            setInitialState(ALIAS_DEFAULT, ComponentState.DISABLED)
            setInitialState(ALIAS_CHRISTMAS, ComponentState.ENABLED)
        }
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val changed = switcher.setActiveIcon(AppIconVariant.CHRISTMAS)

        assertFalse(changed)
        assertEquals(emptyList<Pair<String, Boolean>>(), gateway.setCalls)
    }

    @Test
    fun `repairs state when multiple aliases are enabled`() {
        val gateway = FakeComponentStateGateway().apply {
            setInitialState(ALIAS_DEFAULT, ComponentState.ENABLED)
            setInitialState(ALIAS_CHRISTMAS, ComponentState.ENABLED)
        }
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val changed = switcher.setActiveIcon(AppIconVariant.CHRISTMAS)

        assertTrue(changed)
        assertEquals(
            listOf(
                ALIAS_CHRISTMAS to true,
                ALIAS_DEFAULT to false,
            ),
            gateway.setCalls,
        )
        assertEquals(AppIconVariant.CHRISTMAS, switcher.getActiveIcon())
    }
}
