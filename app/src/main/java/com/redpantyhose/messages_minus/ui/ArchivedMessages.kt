package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.TrashedMessage

/** Chats / Cleaned-up messages, shown in the Archive view once Auto-cleanup
 *  has archived something. */
@Composable
internal fun ArchiveTabs(cleanedCount: Int, showCleaned: Boolean, onShowCleaned: (Boolean) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        FilterChip(
            selected = !showCleaned,
            onClick = { onShowCleaned(false) },
            label = { Text(stringResource(R.string.archive_tab_chats)) }
        )
        FilterChip(
            selected = showCleaned,
            onClick = { onShowCleaned(true) },
            label = { Text(stringResource(R.string.archive_tab_cleaned) + " · " + cleanedCount) }
        )
    }
}

/** Archive → Cleaned-up messages: restore one to its chat, or delete it. */
@Composable
internal fun CleanedUpMessagesList(
    messages: List<TrashedMessage>,
    onRestore: (Long) -> Unit,
    onDeleteForever: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var deleteTarget by remember { mutableStateOf<TrashedMessage?>(null) }
    if (messages.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.archive_cleaned_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(modifier) {
            Text(
                stringResource(R.string.archive_cleaned_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(messages, key = { it.id }) { msg ->
                    TrashMessageRow(
                        msg = msg,
                        onRestore = { onRestore(msg.id) },
                        onDeleteForever = { deleteTarget = msg },
                        showDeletedOn = false
                    )
                }
            }
        }
    }
    deleteTarget?.let { target ->
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.trash_delete_message)) },
            text = { DialogText(String.format(context.getString(R.string.trash_delete_forever_confirm), target.body)) },
            confirmButton = {
                TextButton(onClick = { onDeleteForever(target.id); deleteTarget = null }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
