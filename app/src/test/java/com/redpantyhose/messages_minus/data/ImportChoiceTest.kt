package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #18: one Import row; after the file is picked, Add to my messages or Replace all. */
class ImportChoiceTest {

    private val settings by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui/SettingsScreen.kt") }
            .first { it.isFile }
            .readText()
    }

    @Test
    fun addMergesAtOnce() {
        assertEquals(ImportMode.MERGE, ImportChoice.ADD.mode)
        assertFalse(ImportChoice.ADD.needsConfirm)
    }

    @Test
    fun replaceAllReplacesAfterAConfirm() {
        assertEquals(ImportMode.REPLACE, ImportChoice.REPLACE_ALL.mode)
        assertTrue(ImportChoice.REPLACE_ALL.needsConfirm)
    }

    @Test
    fun theChoiceDialogActsOnTapWithoutRadios() {
        val dialog = settings.substring(
            settings.indexOf("if (importModeDialog) {"),
            settings.indexOf("replaceTotals?.let")
        )
        assertFalse("ImportRadioGroup" in dialog)
        assertTrue("startImport(ImportChoice.ADD)" in dialog)
        assertFalse("startImport(ImportChoice.REPLACE_ALL)" in dialog)
    }

    @Test
    fun replaceAllStartsOnlyFromItsConfirmWithTheCounts() {
        val confirm = settings.substring(
            settings.indexOf("replaceTotals?.let"),
            settings.indexOf("fun reportExport(")
        )
        assertTrue("R.string.settings_replace_confirm_text, chats, messages" in confirm)
        assertTrue("startImport(ImportChoice.REPLACE_ALL)" in confirm)
    }

    @Test
    fun importHasOneRowInSettings() {
        assertEquals(1, Regex("""title = stringResource\(R\.string\.settings_import_title\)""").findAll(settings).count())
        assertFalse("fun ImportRadioGroup(" in settings)
    }
}
