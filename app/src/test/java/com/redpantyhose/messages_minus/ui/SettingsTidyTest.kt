package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Settings that stopped making sense after Mark as spam and the cleanup
 * destinations: Archive is always there, every Block goes through Mark as
 * spam, and the Auto-delete and Spammers texts describe what they do now.
 */
class SettingsTidyTest {

    private val app: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
    }
    private fun main(rel: String) =
        File(app, "src/main/java/com/redpantyhose/messages_minus/$rel").readText()
    private val strings by lazy { File(app, "src/main/res/values/strings_settings.xml").readText() }

    @Test
    fun archiveIsAlwaysAvailable() {
        val store = main("data/SettingsStore.kt")
        assertFalse("the Archiving switch is gone", store.contains("archivingEnabled"))
        assertTrue("upgraded installs drop the old key", store.contains("\"archiving_enabled\""))
        val list = main("ui/ConversationsScreen.kt")
        assertFalse(list.contains("showArchiving"))
        assertTrue(list.contains("IconButton(onClick = { showArchived = true })"))
        assertFalse(strings.contains("settings_archiving_title"))
    }

    @Test
    fun everyBlockOpensMarkAsSpam() {
        for (file in listOf("ui/ChatScreen.kt", "ui/ContactDetailsScreen.kt", "ui/ConversationsScreen.kt")) {
            val src = main(file)
            assertTrue("$file must ask through Mark as spam", src.contains("MarkAsSpamDialog("))
            assertFalse("$file must not make a silent block", src.contains(".blockNumber("))
        }
        assertTrue(main("ui/ConversationsScreen.kt").contains("onBlock = { spamDialogConvo = convo }"))
        assertFalse(main("MainActivity.kt").contains("fun blockNumber("))
    }

    @Test
    fun autoDeleteAndSpammerTextsMatchWhatTheyDo() {
        fun text(key: String) = Regex("""<string name="$key">([^<]*)</string>""")
            .find(strings)?.groupValues?.get(1) ?: error("$key missing")
        assertTrue(text("settings_retention_subtitle").contains("messages from blocked senders"))
        assertTrue(text("settings_retention_trash_desc").contains("messages"))
        assertTrue(text("settings_blocking_subtitle").contains("marked as spam"))
    }
}
