package com.example.upk.appicon

import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_CHRISTMAS
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_DEFAULT
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_NEW_YEAR_GOAT
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_NEW_YEAR_SHEEP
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
            setInitialState(ALIAS_NEW_YEAR_GOAT, ComponentState.DISABLED)
            setInitialState(ALIAS_NEW_YEAR_SHEEP, ComponentState.DISABLED)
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
            setInitialState(ALIAS_NEW_YEAR_GOAT, ComponentState.ENABLED)
        }
        val switcher = PackageManagerAppIconSwitcher(gateway)

        val changed = switcher.setActiveIcon(AppIconVariant.NEW_YEAR_SHEEP)

        assertTrue(changed)
        assertEquals(
            listOf(
                ALIAS_NEW_YEAR_SHEEP to true,
                ALIAS_NEW_YEAR_GOAT to false,
            ),
            gateway.setCalls,
        )
        assertEquals(AppIconVariant.NEW_YEAR_SHEEP, switcher.getActiveIcon())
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
