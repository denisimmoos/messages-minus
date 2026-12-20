package com.redpantyhose.messages_minus.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Spammers dialog must reach every number it counts (#405 follow-up).
 *
 * A reporter had 164 blocked senders: Inbox settings said "164 blocked", but
 * the dialog showed 14 and offered no next page. The rows past the dialog's
 * finite height were clipped, because a plain `Column` in a dialog does not
 * scroll.
 */
class BlockedNumbersListTest {
    private fun locate(path: String): String {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, path)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        error("could not locate $path")
    }

    private val settingsScreen: String by lazy {
        locate("app/src/main/java/com/redpantyhose/messages_minus/ui/InboxSettingsScreen.kt")
    }

    private val dialog: String by lazy {
        locate("app/src/main/java/com/redpantyhose/messages_minus/ui/SpamDialogs.kt")
            .substringAfter("internal fun SpammersDialog(")
    }

    @Test
    fun theCountAndTheRowsComeFromTheSameList() {
        val row = settingsScreen.substringAfter("R.string.settings_blocking_title")
            .substringBefore("settings_delayed_title")
        assertTrue(
            "the subtitle must count the blocked list itself",
            row.contains("settings_blocked_numbers_count, blockedNumbers.size"),
        )
        assertTrue(
            "the screen must hand the dialog the same list it counted",
            Regex("""SpammersDialog\(\s*spammers = blockedNumbers""").containsMatchIn(settingsScreen),
        )
        assertTrue("the dialog must list every spammer", dialog.contains("(spammers + "))
        assertTrue("the dialog must iterate its rows", dialog.contains("rows.forEach"))
        assertEquals(
            "no slice or page size may hide entries the count includes",
            0,
            Regex("""(spammers|rows)\.(take|drop|subList)\(""").findAll(dialog).count(),
        )
    }

    @Test
    fun theRowsLiveInABoundedScrollContainer() {
        val container = dialog.substringBefore("rows.forEach")
        assertTrue(
            "the rows must scroll, or rows past the first screenful are unreachable",
            container.contains("verticalScroll("),
        )
        assertTrue(
            "the scroll container needs a finite height inside a dialog",
            Regex("""heightIn\(max = \d+\.dp\)""").containsMatchIn(container),
        )
    }
}
