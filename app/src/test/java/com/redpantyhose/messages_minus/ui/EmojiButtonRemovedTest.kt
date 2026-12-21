package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #26: the composer has no emoji button and Settings no emoji switch. Emoji
 * come from the keyboard; the reaction bar on a long-pressed message stays.
 */
class EmojiButtonRemovedTest {

    private val main: File by lazy { File(LocaleCatalog.repoRoot(), "app/src/main") }

    private fun src(relative: String): String =
        File(main, "java/com/redpantyhose/messages_minus/$relative").readText()

    @Test
    fun theComposerHasNoEmojiButtonOrPanel() {
        val chat = src("ui/ChatScreen.kt")
        listOf("showEmoji", "onEmojiToggle", "EmojiEmotions", "emojiButtonEnabled").forEach {
            assertFalse("$it is still in the chat", chat.contains(it))
        }
        assertTrue("the reaction bar stays", chat.contains("MessageReactions.EMOJI.forEach"))
    }

    @Test
    fun theSettingAndItsLeftoversAreGone() {
        assertFalse(File(main, "java/com/redpantyhose/messages_minus/data/EmojiGrid.kt").exists())
        assertFalse(src("data/SettingsStore.kt").contains("emojiButtonEnabled"))
        assertFalse(src("data/SettingsStore.kt").contains("emojiRecents"))
        assertFalse(src("ui/InboxSettingsScreen.kt").contains("emoji"))
        assertFalse(src("MainActivity.kt").contains("emojiButtonEnabled"))
        val leftovers = File(main, "res").listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
            .flatMap { it.listFiles().orEmpty().toList() }
            .filter { it.readText().contains("name=\"settings_advanced_emoji_button\"") || it.readText().contains("name=\"icon_emoji\"") }
        assertTrue("emoji strings left in $leftovers", leftovers.isEmpty())
    }

    @Test
    fun upgradedInstallsDropTheStoredEmojiPreferences() {
        assertEquals(
            setOf("emoji_button_enabled", "emoji_recents"),
            SettingsStore.staleKeys(setOf("emoji_button_enabled", "emoji_recents", "theme_mode")).toSet()
        )
    }
}
