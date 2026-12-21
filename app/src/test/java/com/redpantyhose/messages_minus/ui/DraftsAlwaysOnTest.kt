package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #13: unsent text is always kept as a draft. The Drafts switch could turn
 * off the autosave, and typed text was then lost when the chat closed.
 */
class DraftsAlwaysOnTest {

    private val main: File by lazy { File(LocaleCatalog.repoRoot(), "app/src/main") }

    private fun src(relative: String): String =
        File(main, "java/com/redpantyhose/messages_minus/$relative").readText()

    @Test
    fun theAutosaveRunsWhateverTheSettings() {
        val chat = src("ui/ChatScreen.kt")
        assertTrue(chat.contains("if (!draftLoaded) return@LaunchedEffect"))
        assertFalse(chat.contains("draftsEnabled"))
    }

    @Test
    fun noScreenAsksASwitch() {
        listOf(
            "ui/ConversationsScreen.kt", "ui/ConversationPreview.kt", "widget/WidgetContent.kt",
            "ui/InboxSettingsScreen.kt", "ui/SettingsSearch.kt", "data/SettingsStore.kt",
        ).forEach { file ->
            val text = src(file)
            assertFalse("$file still reads the drafts switch", text.contains("draftsEnabled") || text.contains("draftsShown"))
        }
        val leftovers = File(main, "res").listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
            .flatMap { it.listFiles().orEmpty().toList() }
            .filter { it.readText().contains("name=\"settings_drafts_") }
        assertTrue("drafts strings left in $leftovers", leftovers.isEmpty())
    }

    @Test
    fun upgradedInstallsDropTheStoredSwitch() {
        assertEquals(listOf("drafts_enabled"), SettingsStore.staleKeys(setOf("drafts_enabled", "theme_mode")))
    }
}
