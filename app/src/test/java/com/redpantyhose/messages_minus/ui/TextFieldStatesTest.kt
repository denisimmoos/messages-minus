package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFieldStatesTest {

    /** Runs an edit the way a field runs typing: the edit, then the transformation. */
    private fun TextFieldState.type(filter: InputTransformation, edit: TextFieldBuffer.() -> Unit) =
        edit {
            edit()
            with(filter) { transformInput() }
        }

    @Test
    fun aDelegateReadsWhatTheFieldHoldsNow() {
        val state = TextFieldState()
        val text by state
        state.edit { append("Hello") }
        assertEquals("Hello", text)
    }

    @Test
    fun writingThroughTheDelegateReplacesTheText() {
        val state = TextFieldState("Running late")
        var text by state
        text = "On my way"
        assertEquals("On my way", state.text.toString())
        text = ""
        assertEquals("", state.text.toString())
        assertEquals(TextRange(0), state.selection)
    }

    @Test
    fun writingKeepsTheCaretOrMovesItToTheEndOfAShorterText() {
        val state = TextFieldState("Running late", TextRange(7))
        var text by state
        text = "Running very late"
        assertEquals(TextRange(7), state.selection)
        text = "Run"
        assertEquals(TextRange(3), state.selection)
    }

    @Test
    fun aLongGroupNameIsCutNotRefused() {
        val state = TextFieldState()
        state.type(truncateTo(5)) { append("Neighbours") }
        assertEquals("Neigh", state.text.toString())
        state.type(truncateTo(5)) { append("x") }
        assertEquals("Neigh", state.text.toString())
    }

    @Test
    fun aPinTakesUpToSixteenDigitsOnly() {
        assertTrue(PinInput.accepts(""))
        assertTrue(PinInput.accepts("1234567890123456"))
        assertFalse(PinInput.accepts("12345678901234567"))
        assertFalse(PinInput.accepts("12a4"))
        assertFalse(PinInput.accepts("12 4"))
    }
}
