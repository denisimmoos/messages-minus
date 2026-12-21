package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #12: Forward always works. The Inbox switch that could turn it off is gone,
 * and with it the toast that made Forward look broken.
 */
class ForwardingAlwaysOnTest {

    private val main: File by lazy { File(LocaleCatalog.repoRoot(), "app/src/main") }

    private fun src(relative: String): String =
        File(main, "java/com/redpantyhose/messages_minus/$relative").readText()

    @Test
    fun forwardOpensThePickerWithoutAGuard() {
        val forward = src("ui/ChatScreen.kt")
            .substringAfter("fun forwardSelection()")
            .substringBefore("fun shareSelection()")
        assertFalse("Forward still asks a setting", forward.contains("forwardingEnabled"))
        assertFalse("Forward can still end in a toast", forward.contains("Toast"))
        assertTrue("Forward must open the picker", forward.contains("showForwardPicker = true"))
    }

    @Test
    fun theSwitchAndItsSettingAreGone() {
        assertFalse(src("ui/InboxSettingsScreen.kt").contains("settings_forwarding_title"))
        assertFalse(src("ui/SettingsSearch.kt").contains("settings_forwarding_title"))
        assertFalse(src("data/SettingsStore.kt").contains("forwardingEnabled"))
        val res = File(main, "res")
        val leftovers = res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
            .flatMap { it.listFiles().orEmpty().toList() }
            .filter { it.readText().contains("name=\"settings_forwarding_") }
        assertTrue("forwarding strings left in $leftovers", leftovers.isEmpty())
    }

    @Test
    fun upgradedInstallsDropTheStoredSwitch() {
        assertEquals(
            listOf("forwarding_enabled"),
            SettingsStore.staleKeys(setOf("forwarding_enabled", "theme_mode"))
        )
    }
}
