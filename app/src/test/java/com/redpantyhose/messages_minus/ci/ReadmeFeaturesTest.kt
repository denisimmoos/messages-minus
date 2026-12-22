package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The README names settings and menu items exactly as the English app shows them. */
class ReadmeFeaturesTest {

    private val root = LocaleCatalog.repoRoot()
    private val readme = File(root, "README.md").readText()

    private fun english(name: String): String {
        val values = File(root, "app/src/main/res/values")
        val pattern = Regex("""<string name="$name">([^<]+)</string>""")
        return values.listFiles()!!.filter { it.name.endsWith(".xml") }
            .firstNotNullOf { pattern.find(it.readText())?.groupValues?.get(1) }
    }

    @Test
    fun gestureAndShareNamesMatchTheApp() {
        listOf("settings_swipe_actions_title", "message_gestures_title", "share_chat").forEach {
            val label = english(it)
            assertTrue("README lacks **$label**", readme.contains("**$label**"))
        }
        assertTrue(readme.contains("Settings > Chats > ${english("settings_swipe_actions_title")}"))
        assertTrue(readme.contains("Settings > Chats > ${english("message_gestures_title")}"))
    }

    @Test
    fun theOldSwipeSettingNameIsGone() {
        assertTrue(!readme.contains("Settings > Chats > Swipe actions"))
    }

    @Test
    fun ownPatternsOpenAsLinkIsDocumented() {
        assertTrue(readme.contains("**Open as link**"))
        assertTrue(readme.contains("{match}") && readme.contains("{1}"))
    }

    @Test
    fun securityBadgesNameOnlyChecksThatRun() {
        val badges = readme.trimEnd().lines().last()
        val scan = File(root, ".github/workflows/security.yml").readText()
        assertTrue(badges.contains("security.yml?branch=development"))
        listOf("Semgrep", "Trivy", "CodeQL", "MobSF").forEach {
            assertEquals(it, scan.contains("name: $it\n"), badges.contains("/badge/$it-"))
        }
        assertEquals(File(root, ".github/dependabot.yml").exists(), badges.contains("/badge/Dependabot-"))
    }
}
