package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The "Delay before sending" picker in the new Inbox settings dialog must list
 * every delay option inside the dialog window. The option rows once used
 * `fillMaxSize()`, which made each row claim the dialog's whole height and
 * pushed every choice but the first off-screen — the dialog then rendered only
 * "1s". Anchor on the dialog source so the regression cannot return.
 */
class DelayDialogOptionsTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main") }
            .firstOrNull { File(it, "java").isDirectory }
            ?: error("app/src/main not found")
    }

    private val inboxScreen: String by lazy {
        File(main, "java/com/redpantyhose/messages_minus/ui/InboxSettingsScreen.kt").readText()
    }

    private val delayDialog: String by lazy {
        val start = inboxScreen.indexOf("if (delayDialog) {")
        assertTrue("delay dialog block not found in InboxSettingsScreen", start >= 0)
        val end = inboxScreen.indexOf("R.string.common_cancel", start)
        assertTrue("could not find the end of the delay dialog block", end > start)
        inboxScreen.substring(start, end)
    }

    private val choiceRow: String by lazy {
        val controls = File(main, "java/com/redpantyhose/messages_minus/ui/SharedControls.kt").readText()
        val start = controls.indexOf("fun ChoiceRow(")
        assertTrue("ChoiceRow not found in SharedControls", start >= 0)
        controls.substring(start, controls.indexOf("\n}\n", start))
    }

    @Test
    fun theDialogUsesTheSharedRow() {
        assertTrue(delayDialog.contains("ChoiceRow("))
    }

    @Test
    fun eachOptionRowFillsWidthNotHeight() {
        assertTrue(
            "delay option rows must be fillMaxWidth so they stack inside the dialog",
            choiceRow.contains(".fillMaxWidth()")
        )
        assertFalse(
            "a fillMaxSize() option row claims the whole dialog height and hides the rest",
            (delayDialog + choiceRow).contains(".fillMaxSize()")
        )
    }

    @Test
    fun everyDelayOptionIsOffered() {
        assertTrue(
            "the Off/3/5/10 s choices must all be listed",
            delayDialog.contains("DelayedSending.CHOICES.forEach")
        )
        assertTrue(
            "each choice must render its seconds label",
            delayDialog.contains("R.string.settings_countdown_placeholder")
        )
    }

    @Test
    fun theDialogExplainsTheChoice() {
        assertTrue(
            "the delay dialog must explain what the options do",
            delayDialog.contains("R.string.settings_choose_delay")
        )
    }

    @Test
    fun theWholeRowSelectsTheOption() {
        assertTrue(
            "tapping the row, not only the radio, must pick the delay",
            choiceRow.contains(".selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)")
        )
    }
}
