package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.CleanupDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The "after a time" texts say what really happens: archive, move to Trash or delete. */
class CleanupWordingTest {

    private val names = R.string::class.java.fields.associate { it.getInt(null) to it.name }

    private val english: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/res/values/strings_cleanup.xml") }
        .first { it.isFile }
        .readText()

    private fun text(id: Int): String {
        val key = names.getValue(id)
        return Regex("""<string name="$key">([^<]*)</string>""").find(english)?.groupValues?.get(1)
            ?: error("$key missing")
    }

    private val word = mapOf(
        CleanupDestination.ARCHIVE to "Archive",
        CleanupDestination.TRASH to "Trash",
        CleanupDestination.DELETE to "Delete",
    )

    @Test
    fun theOptionNamesTheChosenDestination() {
        for (d in CleanupDestination.entries) {
            assertTrue("${text(CleanupWording.afterTime(d))} for $d", text(CleanupWording.afterTime(d)).contains(word.getValue(d)))
            assertTrue("${text(CleanupWording.summaryAfter(d))} for $d", text(CleanupWording.summaryAfter(d)).contains(word.getValue(d)))
        }
    }

    @Test
    fun eachDestinationHasItsOwnTexts() {
        val all = CleanupDestination.entries
        assertEquals(all.size, all.map { CleanupWording.afterTime(it) }.toSet().size)
        assertEquals(all.size, all.map { CleanupWording.summaryAfter(it) }.toSet().size)
        assertEquals(all.size, all.map { CleanupWording.hint(it) }.toSet().size)
    }

    @Test
    fun theDialogUsesTheChosenDestination() {
        val dialog = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui/SenderCleanupDialog.kt") }
            .first { it.isFile }
            .readText()
        assertTrue(dialog.contains("stringResource(CleanupWording.afterTime(destination))"))
        assertTrue(dialog.contains("stringResource(CleanupWording.summaryAfter(rule.destination)"))
    }
}
