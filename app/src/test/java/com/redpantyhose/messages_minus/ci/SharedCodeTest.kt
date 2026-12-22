package com.redpantyhose.messages_minus.ci

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Code that was copied all over the app lives in one place; new copies fail here. */
class SharedCodeTest {

    private val root: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "app/src/main/java").isDirectory }
    }

    private val sources: Map<String, String> by lazy {
        File(root, "app/src/main/java").walk().filter { it.extension == "kt" }
            .associate { it.name to it.readText() }
    }

    private fun filesWith(text: String) = sources.filterValues { it.contains(text) }.keys

    @Test
    fun onlyTheSharedHelperKeepsABroadcastOpen() {
        assertEquals(setOf("ReceiverWork.kt"), filesWith("= goAsync()"))
    }

    @Test
    fun aHelperThatKeepsABroadcastOpenAlwaysFinishesIt() {
        val cleanup = sources.getValue("ReceiverWork.kt").substringAfter("} finally {")
        assertTrue(cleanup.contains("pendingResult.finish()"))
    }

    @Test
    fun everyDialogChoiceIsTheSharedRow() {
        // The chat menu's SIM entries are menu items, not dialog choices.
        assertEquals(setOf("SharedControls.kt", "ChatScreen.kt"), filesWith(" RadioButton("))
        val dialogs = filesWith(" ChoiceRow(") - "SharedControls.kt"
        assertEquals(dialogs, dialogs.intersect(filesWith("Modifier.selectableGroup()")))
        assertTrue(sources.getValue("SharedControls.kt").contains("role = Role.RadioButton"))
    }

    @Test
    fun theDuplicateScriptsLookAtTheRealSources() {
        val scripts = File(root, ".agents/skills/duplicate-code/scripts").listFiles { f: File -> f.extension == "py" }!!
        assertEquals(2, scripts.size)
        for (script in scripts) {
            val path = Regex("""app/src/main/java/[\w/]+""").find(script.readText())?.value
            assertTrue("${script.name} searches $path", path != null && File(root, path).walk().any { it.extension == "kt" })
        }
    }

    @Test
    fun noTextIsStoredTwiceInEveryLanguage() {
        val res = File(root, "app/src/main/res")
        val locales = res.listFiles { f: File -> f.name.startsWith("values") }!!
            .map { dir -> dir.listFiles { f: File -> f.name.startsWith("strings") }!!.joinToString("\n") { it.readText() } }
            .filter { it.isNotEmpty() }
            .map { xml ->
                Regex("""<string name="(\w+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
                    .findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
            }
        assertEquals(14, locales.size)
        val names = locales.maxBy { it.size }.keys
        val copies = names.groupBy { name -> locales.map { it[name] } }.values
            .map { it.toSet() }.filter { it.size > 1 && it !in SAME_WORD_OTHER_MEANING }
        assertEquals(emptyList<Set<String>>(), copies)
    }

    private companion object {
        /** Same words today, but a screen title, a button and a notice may need to differ later. */
        val SAME_WORD_OTHER_MEANING = setOf(
            setOf("diagnostics_copy", "crash_report_copy", "notif_action_copy", "copy_phone_copy"),
            setOf("mms_check_country", "transfer_log_meta"),
            setOf("icon_send", "chat_location_send"),
            setOf("common_unblock", "chat_unblock", "chat_unblock_number"),
            setOf("spammers_unblocked", "chat_number_unblocked"),
            setOf("permission_notifications", "settings_notif_title"),
            setOf("chat_moved_to_spam", "chat_number_blocked"),
            setOf("trash_title", "settings_trash_title"),
            setOf("cleanup_dest_trash", "message_gesture_trash"),
            setOf("notif_scheduled_channel_title", "settings_scheduled_title"),
            setOf("settings_section_chats", "settings_inbox_title"),
            setOf("settings_blocking_title", "settings_blocked_numbers_title"),
            setOf("settings_retention_blocked", "conversations_spam_blocked"),
            setOf("settings_import_title", "settings_import"),
            setOf("settings_save", "copy_save")
        )
    }
}
