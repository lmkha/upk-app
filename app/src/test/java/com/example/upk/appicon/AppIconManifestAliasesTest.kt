package com.example.upk.appicon

import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.ALIAS_DEFAULT
import com.example.upk.appicon.PackageManagerAppIconSwitcher.Companion.aliasClassName
import com.example.upk.appicon.domain.models.AppIconVariant
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import org.w3c.dom.NodeList

class AppIconManifestAliasesTest {

    // ---------- AndroidManifest aliases ----------

    @Test
    fun `every AppIconVariant alias is declared in AndroidManifest with exact class name`() {
        val expectedNames = AppIconVariant.entries.map { it.aliasClassName() }

        val actualNames = parseLauncherAliases().map { it.name }

        assertEquals(actualNames.size, actualNames.toSet().size)
        assertEquals(expectedNames.toSet(), actualNames.toSet())
    }

    @Test
    fun `only the default launcher alias is enabled by default`() {
        val aliases = parseLauncherAliases()

        val enabledAliases = aliases.filter { it.enabled }.map { it.name }.toSet()

        assertEquals(setOf(ALIAS_DEFAULT), enabledAliases)
    }

    @Test
    fun `every launcher alias is exported and targets MainActivity with launcher intent filter`() {
        val aliases = parseLauncherAliases()

        assertTrue(aliases.isNotEmpty())
        aliases.forEach { alias ->
            assertTrue("Alias ${alias.name} must be exported", alias.exported)
            assertEquals(TARGET_MAIN_ACTIVITY, alias.targetActivity)
            assertTrue(
                "Alias ${alias.name} must declare MAIN/LAUNCHER intent filter",
                alias.hasLauncherIntentFilter,
            )
        }
    }

    private fun parseLauncherAliases(): List<ManifestActivityAlias> {
        val manifestFile = locateManifestFile()
        val document = DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(manifestFile)

        return document.getElementsByTagName("activity-alias")
            .asElements()
            .map { element ->
                val enabledAttr = element.getAttributeNS(ANDROID_NS, "enabled")
                ManifestActivityAlias(
                    name = element.getAttributeNS(ANDROID_NS, "name"),
                    enabled = enabledAttr.isEmpty() || enabledAttr == "true",
                    exported = element.getAttributeNS(ANDROID_NS, "exported") == "true",
                    targetActivity = element.getAttributeNS(ANDROID_NS, "targetActivity"),
                    hasLauncherIntentFilter = element.hasLauncherIntentFilter(),
                )
            }
    }

    private fun locateManifestFile(): File {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        return candidates.firstOrNull(File::isFile)
            ?: error("Could not locate AndroidManifest.xml from ${System.getProperty("user.dir")}")
    }

    private fun Element.hasLauncherIntentFilter(): Boolean =
        getElementsByTagName("intent-filter")
            .asElements()
            .any { filter ->
                val hasMainAction = filter.getElementsByTagName("action")
                    .asElements()
                    .any { it.getAttributeNS(ANDROID_NS, "name") == ACTION_MAIN }
                val hasLauncherCategory = filter.getElementsByTagName("category")
                    .asElements()
                    .any { it.getAttributeNS(ANDROID_NS, "name") == CATEGORY_LAUNCHER }
                hasMainAction && hasLauncherCategory
            }

    private fun NodeList.asElements(): List<Element> =
        (0 until length).mapNotNull { item(it) as? Element }

    private data class ManifestActivityAlias(
        val name: String,
        val enabled: Boolean,
        val exported: Boolean,
        val targetActivity: String,
        val hasLauncherIntentFilter: Boolean,
    )

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val TARGET_MAIN_ACTIVITY = "com.example.upk.MainActivity"
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"
    }
}
