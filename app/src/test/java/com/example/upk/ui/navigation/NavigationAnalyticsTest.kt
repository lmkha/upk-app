package com.example.upk.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationAnalyticsTest {

    private fun discoverConcreteDestinationClasses(
        root: Class<*> = Destination::class.java,
    ): List<Class<*>> = root.declaredClasses.flatMap { nestedClass ->
        val self = if (!nestedClass.isInterface && Destination::class.java.isAssignableFrom(nestedClass)) {
            listOf(nestedClass)
        } else {
            emptyList()
        }
        self + discoverConcreteDestinationClasses(nestedClass)
    }

    // ---------- Exhaustive Destination coverage ----------

    @Test
    fun `every Screen destination is registered in RegisteredAnalyticsScreens`() {
        val discoveredScreenClasses = discoverConcreteDestinationClasses()
            .filter { Destination.Screen::class.java.isAssignableFrom(it) }
            .toSet()

        val registeredClasses = RegisteredAnalyticsScreens.map { it::class.java }

        assertEquals(discoveredScreenClasses.size, registeredClasses.size)
        assertEquals(discoveredScreenClasses, registeredClasses.toSet())
    }

    @Test
    fun `every Graph destination is excluded from RegisteredAnalyticsScreens and returns null`() {
        val discoveredGraphClasses = discoverConcreteDestinationClasses()
            .filter { Destination.Graph::class.java.isAssignableFrom(it) }
        val registeredClasses = RegisteredAnalyticsScreens.map { it::class.java }.toSet()

        assertTrue(discoveredGraphClasses.isNotEmpty())
        discoveredGraphClasses.forEach { graphClass ->
            assertTrue(graphClass !in registeredClasses)
            val graphInstance = graphClass.getField("INSTANCE").get(null) as Destination.Graph
            assertNull(graphInstance.toAnalyticsScreenName())
        }
    }

    @Test
    fun `every registered Screen destination has a unique non-blank snake_case analytics name`() {
        val snakeCasePattern = Regex("^[a-z][a-z0-9_]*$")

        val names = RegisteredAnalyticsScreens.map { it.toAnalyticsScreenName() }

        assertEquals(RegisteredAnalyticsScreens.size, names.distinct().size)
        names.forEach { name ->
            assertTrue("Expected snake_case name but got '$name'", snakeCasePattern.matches(name))
        }
    }

    // ---------- Expected screen mappings and route resolution ----------

    @Test
    fun `maps each Screen destination to its expected analytics screen name`() {
        val actualMappings = RegisteredAnalyticsScreens.associateWith { screen ->
            screen.toAnalyticsScreenName()
        }

        val expectedMappings = mapOf(
            Destination.MainGraph.Home to "home",
            Destination.SettingsGraph.Settings to "setting",
            Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep to "setting_appearance_tutorial",
            Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep to "setting_appearance_home_tutorial",
        )

        assertEquals(expectedMappings, actualMappings)
    }

    @Test
    fun `resolveAnalyticsScreenName returns matching screen name for each registered screen`() {
        RegisteredAnalyticsScreens.forEach { screen ->
            val resolvedName = resolveAnalyticsScreenName { routeClass ->
                routeClass == screen::class
            }

            assertEquals(screen.toAnalyticsScreenName(), resolvedName)
        }
    }

    @Test
    fun `resolveAnalyticsScreenName returns null when no screen route matches`() {
        val resolvedName = resolveAnalyticsScreenName { false }

        assertNull(resolvedName)
    }
}
