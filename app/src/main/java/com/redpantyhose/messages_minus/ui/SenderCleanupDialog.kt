package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.CleanupDestination
import com.redpantyhose.messages_minus.data.SenderCleanupMode
import com.redpantyhose.messages_minus.data.SenderCleanupPolicy
import com.redpantyhose.messages_minus.data.SenderCleanupRule

/** The sheet row's second line: what the rule does, or Off. */
@Composable
internal fun senderCleanupSummary(rule: SenderCleanupRule): String = when (rule.mode) {
    SenderCleanupMode.OFF -> stringResource(R.string.cleanup_off)
    SenderCleanupMode.KEEP_LAST -> stringResource(CleanupWording.summaryKeep(rule.destination), rule.keepCount)
    SenderCleanupMode.AFTER_TIME -> {
        val (days, minutes) = SenderCleanupPolicy.split(rule.minutes)
        val parts = buildList {
            if (days > 0) add(stringResource(R.string.cleanup_unit_days, days))
            if (minutes > 0 || days == 0) add(stringResource(R.string.cleanup_unit_minutes, minutes))
        }
        stringResource(CleanupWording.summaryAfter(rule.destination), parts.joinToString(" "))
    }
}

/**
 * Per-sender cleanup: off, clean up after a time, or keep the newest N. Only
 * the chosen mode's fields can be edited; the other's stay visible, greyed.
 */
@Composable
internal fun SenderCleanupDialog(
    senderName: String,
    initial: SenderCleanupRule,
    onSave: (SenderCleanupRule) -> Unit,
    onDismiss: () -> Unit
) {
    val (initialDays, initialMinutes) = SenderCleanupPolicy.split(initial.minutes)
    var mode by remember { mutableStateOf(initial.mode) }
    var days by remember { mutableStateOf(initialDays.toString()) }
    var minutes by remember { mutableStateOf(initialMinutes.toString()) }
    var count by remember { mutableStateOf(initial.keepCount.toString()) }
    var destination by remember { mutableStateOf(initial.destination) }

    fun current() = SenderCleanupPolicy.normalized(
        SenderCleanupRule(
            mode = mode,
            minutes = SenderCleanupPolicy.totalMinutes(days.toIntOrNull() ?: 0, minutes.toIntOrNull() ?: 0),
            keepCount = count.toIntOrNull() ?: SenderCleanupPolicy.DEFAULT_KEEP,
            destination = destination
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cleanup_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DialogText(
                    stringResource(R.string.cleanup_intro, senderName),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                CleanupModeRow(stringResource(R.string.cleanup_off), mode == SenderCleanupMode.OFF) {
                    mode = SenderCleanupMode.OFF
                }
                CleanupModeRow(stringResource(CleanupWording.afterTime(destination)), mode == SenderCleanupMode.AFTER_TIME) {
                    mode = SenderCleanupMode.AFTER_TIME
                }
                val timeOn = mode == SenderCleanupMode.AFTER_TIME
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 40.dp, bottom = 4.dp)
                ) {
                    CleanupNumberField(stringResource(R.string.cleanup_days), days, timeOn) { days = it }
                    CleanupNumberField(stringResource(R.string.cleanup_minutes), minutes, timeOn) { minutes = it }
                }
                Text(
                    stringResource(R.string.cleanup_max_days),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp, bottom = 8.dp)
                )
                CleanupModeRow(stringResource(CleanupWording.keepLast(destination)), mode == SenderCleanupMode.KEEP_LAST) {
                    mode = SenderCleanupMode.KEEP_LAST
                }
                Row(Modifier.padding(start = 40.dp, bottom = 8.dp)) {
                    CleanupNumberField(
                        stringResource(R.string.cleanup_messages), count, mode == SenderCleanupMode.KEEP_LAST
                    ) { count = it }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                CleanupDestinationPicker(
                    selected = destination,
                    enabled = mode != SenderCleanupMode.OFF,
                    onSelect = { destination = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(current()) }) { Text(stringResource(R.string.cleanup_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
internal fun CleanupModeRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun CleanupNumberField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onChange(text.filter(Char::isDigit).take(6)) },
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(96.dp)
    )
}

/** Every text that names what happens to cleaned messages follows the chosen destination. */
internal object CleanupWording {
    fun label(d: CleanupDestination): Int = when (d) {
        CleanupDestination.ARCHIVE -> R.string.cleanup_dest_archive
        CleanupDestination.TRASH -> R.string.cleanup_dest_trash
        CleanupDestination.DELETE -> R.string.cleanup_dest_delete
    }

    fun hint(d: CleanupDestination): Int = when (d) {
        CleanupDestination.ARCHIVE -> R.string.cleanup_dest_archive_hint
        CleanupDestination.TRASH -> R.string.cleanup_dest_trash_hint
        CleanupDestination.DELETE -> R.string.cleanup_dest_delete_hint
    }

    /** The "after a time" option in the dialog. */
    fun afterTime(d: CleanupDestination): Int = when (d) {
        CleanupDestination.ARCHIVE -> R.string.cleanup_after_time_archive
        CleanupDestination.TRASH -> R.string.cleanup_after_time_trash
        CleanupDestination.DELETE -> R.string.cleanup_after_time_delete
    }

    /** The "keep only the last messages" option in the dialog: it says where the
     *  older ones go, as the time option does. */
    fun keepLast(d: CleanupDestination): Int = when (d) {
        CleanupDestination.ARCHIVE -> R.string.cleanup_keep_last_archive
        CleanupDestination.TRASH -> R.string.cleanup_keep_last_trash
        CleanupDestination.DELETE -> R.string.cleanup_keep_last_delete
    }

    /** The one-line summary of a "keep last" rule. */
    fun summaryKeep(d: CleanupDestination): Int = when (d) {
        CleanupDestination.ARCHIVE -> R.string.cleanup_summary_keep_archive
        CleanupDestination.TRASH -> R.string.cleanup_summary_keep_trash
        CleanupDestination.DELETE -> R.string.cleanup_summary_keep_delete
    }

    /** The contact page's one-line summary of an "after a time" rule. */
    fun summaryAfter(d: CleanupDestination): Int = when (d) {
        CleanupDestination.ARCHIVE -> R.string.cleanup_summary_after_archive
        CleanupDestination.TRASH -> R.string.cleanup_summary_after_trash
        CleanupDestination.DELETE -> R.string.cleanup_summary_after_delete
    }
}

/** Archive, Trash or Delete for the messages a rule cleans up. */
@Composable
internal fun CleanupDestinationPicker(
    selected: CleanupDestination,
    enabled: Boolean,
    onSelect: (CleanupDestination) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.cleanup_destination), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            CleanupDestination.entries.forEachIndexed { index, d ->
                val danger = d == CleanupDestination.DELETE
                SegmentedButton(
                    selected = selected == d,
                    onClick = { onSelect(d) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = CleanupDestination.entries.size),
                    colors = if (danger) SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.errorContainer,
                        activeContentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) else SegmentedButtonDefaults.colors(),
                    icon = {}
                ) {
                    Text(stringResource(CleanupWording.label(d)), maxLines = 1)
                }
            }
        }
        Text(
            stringResource(CleanupWording.hint(selected)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
