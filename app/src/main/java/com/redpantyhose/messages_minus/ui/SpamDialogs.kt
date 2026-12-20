package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.BlockedNumber
import com.redpantyhose.messages_minus.data.SpamMode
import java.text.DateFormat
import java.util.Date

/**
 * Confirms Mark as spam from the long-press sheet. The user picks what
 * happens to new messages from the number, and whether the chat that is
 * already there goes to Trash.
 */
@Composable
internal fun MarkAsSpamDialog(
    senderName: String,
    onConfirm: (mode: SpamMode, trashChat: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(SpamMode.DEFAULT) }
    var trashChat by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.spam_mark_title, senderName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(R.string.spam_mark_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SpamModeRow(
                    label = stringResource(R.string.spam_mode_delete),
                    hint = stringResource(R.string.spam_mode_delete_hint),
                    selected = mode == SpamMode.DELETE,
                    onSelect = { mode = SpamMode.DELETE }
                )
                SpamModeRow(
                    label = stringResource(R.string.spam_mode_keep),
                    hint = stringResource(R.string.spam_mode_keep_hint),
                    selected = mode == SpamMode.KEEP,
                    onSelect = { mode = SpamMode.KEEP }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .toggleable(value = trashChat, role = Role.Checkbox, onValueChange = { trashChat = it })
                ) {
                    Checkbox(checked = trashChat, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.spam_trash_chat), style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mode, trashChat) }) {
                Text(stringResource(R.string.spam_mark), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
internal fun SpamModeRow(label: String, hint: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The meta line under a spammer: when it was marked, what happens to its
 *  messages, and how many it has sent since. */
@Composable
internal fun spammerMeta(entry: BlockedNumber): String {
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.timestamp))
    val mode = stringResource(
        if (entry.mode == SpamMode.DELETE) R.string.spammers_mode_delete else R.string.spammers_mode_keep
    )
    val since = pluralStringResource(R.plurals.spammers_since, entry.arrivals, entry.arrivals)
    return listOf(stringResource(R.string.spammers_marked, date), mode, since).joinToString(" · ")
}

/**
 * Settings › Spammers: every number marked as spam. Unblocking leaves the row
 * in place with an Undo until the dialog closes, so a slip can be taken back.
 *
 * The list scrolls inside a bounded height: a dialog whose text slot is a
 * plain `Column` clips its rows instead of scrolling (#405 follow-up).
 */
@Composable
internal fun SpammersDialog(
    spammers: List<BlockedNumber>,
    nameFor: (String) -> String?,
    onUnblock: (BlockedNumber) -> Unit,
    onUndo: (BlockedNumber) -> Unit,
    onDismiss: () -> Unit
) {
    // Entries unblocked while the dialog is open; they stay listed for Undo.
    val unblocked = remember { mutableStateListOf<BlockedNumber>() }
    val rows = remember(spammers, unblocked.size) {
        (spammers + unblocked.filter { u -> spammers.none { it.number == u.number } })
            .sortedByDescending { it.timestamp }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_blocked_numbers_title)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (rows.isEmpty()) {
                    Text(
                        stringResource(R.string.settings_blocked_numbers_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                rows.forEach { entry ->
                    val isUnblocked = unblocked.any { it.number == entry.number }
                    SpammerRow(
                        name = nameFor(entry.number) ?: BidiText.ltr(formatPhoneNumber(entry.number)),
                        meta = if (isUnblocked) stringResource(R.string.spammers_unblocked) else spammerMeta(entry),
                        actionLabel = stringResource(if (isUnblocked) R.string.action_undo else R.string.common_unblock),
                        onAction = {
                            if (isUnblocked) {
                                unblocked.removeAll { it.number == entry.number }
                                onUndo(entry)
                            } else {
                                unblocked.add(entry)
                                onUnblock(entry)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    )
}

@Composable
internal fun SpammerRow(name: String, meta: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onAction) { Text(actionLabel) }
    }
}
