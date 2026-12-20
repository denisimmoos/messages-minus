package com.redpantyhose.messages_minus.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The emoji button belongs with the inbox controls in both settings trees. */
class EmojiButtonPlacementTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main") }
            .firstOrNull { File(it, "java").isDirectory }
            ?: error("app/src/main not found")
    }

    private fun source(relativePath: String): String =
        File(main, "java/com/redpantyhose/messages_minus/$relativePath").readText()

    @Test
    fun theRedesignedInboxScreenOwnsTheEmojiSwitch() {
        val inbox = source("ui/InboxSettingsScreen.kt")
        assertTrue(
            "Inbox settings must draw the emoji switch",
            inbox.contains("R.string.settings_advanced_emoji_button")
        )
        assertTrue(
            "the switch must write the emoji setting",
            inbox.contains("vm.settings.emojiButtonEnabled = it")
        )

        val advanced = source("ui/AdvancedSettingsScreen.kt")
        assertFalse(
            "Advanced settings must no longer draw the emoji switch",
            advanced.contains("R.string.settings_advanced_emoji_button")
        )
    }

    @Test
    fun settingsSearchSendsEmojiResultsToTheInbox() {
        val search = source("ui/SettingsSearch.kt")
        val newInbox = search.substringAfter("screen(Route.INBOX, R.string.settings_inbox_title,")
            .substringBefore("screen(Route.INBOX_RULES,")
        assertTrue(
            "redesigned search must place emoji on Inbox settings",
            newInbox.contains("R.string.settings_advanced_emoji_button")
        )

        val newAdvanced = search.substringAfter("screen(Route.ADVANCED, R.string.settings_advanced_title,")
            .substringBefore("screen(Route.NOTIFICATIONS,")
        assertFalse(
            "redesigned search must not place emoji on Advanced",
            newAdvanced.contains("R.string.settings_advanced_emoji_button")
        )
    }
}
