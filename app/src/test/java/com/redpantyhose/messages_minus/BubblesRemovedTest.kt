package com.redpantyhose.messages_minus

import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #8: chat bubbles are gone. A new message is an ordinary notification whose
 * tap opens the chat in the app. The conversation shortcut stays: it is what
 * files the notification under Conversations with the contact's picture.
 */
class BubblesRemovedTest {

    private val root: File by lazy { LocaleCatalog.repoRoot() }
    private val main: File by lazy { File(root, "app/src/main") }

    private fun src(relative: String): String =
        File(main, "java/com/redpantyhose/messages_minus/$relative").readText()

    private fun allSources(dir: File): String =
        dir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .joinToString("\n") { it.readText() }

    @Test
    fun theBubbleWindowIsGone() {
        assertFalse(File(main, "java/com/redpantyhose/messages_minus/BubbleChatActivity.kt").exists())
        assertFalse(File(main, "java/com/redpantyhose/messages_minus/sms/NotificationBubble.kt").exists())
        val manifest = File(main, "AndroidManifest.xml").readText()
        assertFalse("the bubble activity is still declared", manifest.contains("BubbleChatActivity"))
        assertFalse("an activity can still be embedded in a bubble", manifest.contains("allowEmbedded"))
    }

    @Test
    fun noNotificationCarriesBubbleMetadata() {
        val code = allSources(File(main, "java"))
        listOf(
            "setBubbleMetadata", "BubbleMetadata", "BubbleHost", "isBubbleLaunch",
            "ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS", "areBubblesAllowed", "canBubble()",
        ).forEach { assertFalse("$it is still in the app", code.contains(it)) }
    }

    @Test
    fun theNotificationStillNamesItsConversationShortcut() {
        val poster = src("sms/SmsSupport.kt")
        assertTrue(poster.contains("ConversationShortcut.ensureShortcut("))
        assertTrue(poster.contains(".setShortcutId(ConversationShortcut.shortcutId("))
        assertTrue(poster.contains(".addPerson("))
        val shortcut = src("sms/ConversationShortcut.kt")
        assertTrue(
            "the shortcut opens the chat in the app",
            shortcut.contains("MainActivity::class.java") &&
                shortcut.contains("putExtra(\"open_conversation_address\", address)")
        )
    }

    @Test
    fun theSettingsAndTheirStringsAreGone() {
        val keys = listOf(
            "settings_bubbles_title", "settings_bubble_back_closes_title",
            "settings_bubble_back_closes_subtitle", "contact_bubble_conversation",
        )
        val res = File(main, "res")
        val leftovers = res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
            .flatMap { dir -> dir.listFiles().orEmpty().toList() }
            .filter { file -> keys.any { file.readText().contains("name=\"$it\"") } }
            .map { "${it.parentFile.name}/${it.name}" }
        assertTrue("bubble strings left in $leftovers", leftovers.isEmpty())
        val store = src("data/SettingsStore.kt")
        assertFalse(store.contains("bubbleBackCloses"))
        assertFalse(store.contains("bubblesFor("))
    }

    @Test
    fun upgradedInstallsDropTheBubblePreferences() {
        val stored = setOf("bubble_back_closes", "bubble_off_12", "bubble_off_7", "theme_mode", "swipe_actions_enabled")
        assertEquals(
            setOf("bubble_back_closes", "bubble_off_12", "bubble_off_7"),
            SettingsStore.staleKeys(stored).toSet()
        )
    }

    @Test
    fun otherRetiredKeysAreStillDropped() {
        assertEquals(listOf("font_family"), SettingsStore.staleKeys(setOf("font_family", "theme_mode")))
    }
}
