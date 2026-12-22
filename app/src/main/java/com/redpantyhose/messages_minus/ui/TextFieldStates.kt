package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.ui.text.TextRange
import kotlin.reflect.KProperty
import com.redpantyhose.messages_minus.data.BackupCrypto

/** Lets a screen read and write a field's text as a plain String: `var query by queryState`. */
internal operator fun TextFieldState.getValue(thisRef: Any?, property: KProperty<*>): String =
    text.toString()

/** Replaces the whole text and puts the caret at the end. */
internal operator fun TextFieldState.setValue(thisRef: Any?, property: KProperty<*>, value: String) {
    if (value.contentEquals(text)) return
    // A write replaces the whole text (a restored draft, a cleared
    // field), so the caret goes to the end and typing carries on there.
    edit {
        replace(0, length, value)
        selection = TextRange(length)
    }
}

/** Cuts typed or pasted text after [max] characters instead of refusing it. */
internal fun truncateTo(max: Int) = InputTransformation {
    if (length > max) delete(max, length)
}

internal object PinInput {
    const val MAX_LENGTH = BackupCrypto.PIN_MAX_DIGITS

    fun accepts(text: CharSequence): Boolean =
        text.length <= MAX_LENGTH && text.all { it.isDigit() }

    /** An edit that would leave anything but up to 16 digits is undone as a whole. */
    val digitsOnly = InputTransformation {
        if (!accepts(asCharSequence())) revertAllChanges()
    }
}
